# 小程式 RTMP ↔ LiveKit 閘道器（試驗）

> **試驗功能，預設關閉，勿用於生產。** 小程式音影片經 RTMP 轉碼中轉，端到端延遲預計為**秒級**（通常 1~3 秒，弱網更高），明顯差於 PC / H5 / App 的 WebRTC 直連；回聲消除、資源成本、真機相容性均未經驗收。

## 1. 為什麼需要閘道器

微信小程式不能執行 `livekit-client`（無 WebRTC），原生 `live-pusher` 只能推 RTMP，`live-player` 只能拉 RTMP / FLV。閘道器在不更換 LiveKit 的前提下把小程式接入同一個房間：

```
小程式 live-pusher ──RTMP──▶ LiveKit Ingress ──WebRTC──▶ LiveKit 房間 ◀──WebRTC── PC / H5 / App
                                                              │
                         每個遠端參與者 1 路 Track Composite Egress
                                                              ▼
小程式 live-player ◀──RTMP── SRS（推流、播放均回撥閘道器權限驗證）◀──RTMP──┘
```

- 小程式自己的 Ingress 參與者 identity 即後端 Token 內的 userId（不加字尾），與 PC / App 同帳號進房時沿用 LiveKit 同 identity 互踢；後端 webhook 的 joined / left 照常生效，**無需修改 Java 程式碼**。
- 每個遠端單獨一路流，**從不混入小程式自己的聲音**；影片螢幕共享優先、攝像頭回退；Egress、Agent、SIP 等非業務參與者不轉出。
- 群通話一個遠端一路 live-player，單會話預設最多 4 路，超出部分如實返回 `overflow`。

## 2. 目錄

| 檔案 | 說明 |
| --- | --- |
| `src/server.mjs` | 入口：小程式會話 API（8090）+ SRS 回撥（8091，僅迴環） |
| `src/session-manager.mjs` | 會話、租約、Ingress / Egress 生命週期、SRS 權限驗證、殘留回收 |
| `src/jwt.mjs` | 驗證後端簽發的房間 Token（HS256）、簽發管理 Token |
| `src/livekit-api.mjs` | LiveKit Twirp API 最小客戶端（無第三方依賴） |
| `src/config.mjs` | 環境變數配置，`MP_GATEWAY_ENABLED=true` 才允許啟動 |
| `docker-compose.yml` | 獨立試驗環境：Redis + LiveKit + Ingress + Egress + SRS + 閘道器 |
| `srs.conf` | SRS 配置，HTTP 回撥權限驗證 |
| `.env.example` | 憑據與地址佔位，複製為 `.env` 使用 |

閘道器程序只使用 Node.js 22 內建模組（`http`、`crypto`、`fetch`），無需安裝 npm 依賴；執行時依賴 LiveKit Server、Ingress、Egress 與 SRS，由同目錄 `docker-compose.yml` 一併啟動。

## 3. 本機迴環聯調

與上級目錄 `../docker-compose.yml`（LiveKit-only PoC）**二選一**，兩者都佔用 7880 等埠。

```bash
cd script/livekit-poc/mp-gateway
docker compose -f ../docker-compose.yml down   # 停掉 LiveKit-only PoC
cp .env.example .env                           # 填寫與後端 yudao.im.rtc.api-key / api-secret 一致的憑據，MP_GATEWAY_ENABLED=true
docker compose up -d
docker compose logs -f mp-gateway              # 看到「小程式閘道器已啟動（試驗功能）」
curl -s http://127.0.0.1:8090/healthz          # {"status":"ok"}
```

- 全部服務使用 `network_mode: host`。macOS 需 Docker Desktop 4.34+，並在 Settings → Resources → Network 勾選「Enable host networking」，否則容器能啟動但埠不通。
- 後端 `yudao.im.rtc.livekit-url` 仍為 `ws://127.0.0.1:7880`；webhook 預設回撥 `http://127.0.0.1:48080/admin-api/im/livekit/webhook`。
- 本機埠：LiveKit 7880 / 7881 / 7882udp，Ingress RTMP 1935、WHIP 18080、relay 19090、UDP 7885，Egress 健康檢查 18082，SRS 1936，Redis 16379，閘道器 8090 / 8091。LiveKit HTTP、SRS、Redis、閘道器預設只監聽迴環；**Ingress RTMP 與 LiveKit 媒體埠會監聽所有網路卡**（推流靠一次性 stream key 權限驗證），在不可信區域網中請配合防火牆。

### 3.1 用 FFmpeg 模擬小程式

1. 用 H5 或 PC 帳號 A 發起通話，帳號 B（模擬小程式端）取得同一房間的 Token（例如在 H5 發起 / 接聽介面響應中取得 `token`，**只在本機終端使用，勿寫日誌或提交**）。
2. 建立會話：

   ```bash
   curl -s -X POST -H "Authorization: Bearer $ROOM_TOKEN" http://127.0.0.1:8090/mp-rtc/sessions
   ```

3. 用返回的 `pushUrl` 推測試流（模擬 live-pusher）：

   ```bash
   ffmpeg -re -f lavfi -i testsrc=size=640x360:rate=15 -f lavfi -i sine=frequency=440 \
     -c:v libx264 -preset veryfast -tune zerolatency -g 15 -c:a aac -ar 48000 -f flv "$PUSH_URL"
   ```

   帳號 A 的頁面應出現 B 的測試畫面與提示音；會話查詢 `publishing` 變為 `true`。
4. 每 2 秒查詢會話（同時續租），待遠端 A 的 `state` 為 `ready` 後，用 `playUrl` 拉流（模擬 live-player）：

   ```bash
   curl -s -H "Authorization: Bearer $SESSION_TOKEN" http://127.0.0.1:8090/mp-rtc/sessions/$SESSION_ID
   ffplay -fflags nobuffer -flags low_delay "$PLAY_URL"
   ```

5. 反向驗證：去掉 `playUrl` 的 `token` 引數或改錯一位，SRS 應拒絕播放；停止查詢超過 `leaseTtlMs`，或 `DELETE` 會話後，Ingress、Egress 應被釋放（`docker compose logs mp-gateway` 有「會話已關閉」）。

## 4. 配置

| 變數 | 預設值 | 說明 |
| --- | --- | --- |
| `MP_GATEWAY_ENABLED` | 無 | 必須為 `true` 才啟動 |
| `MP_GATEWAY_API_HOST` / `_PORT` | `127.0.0.1` / `8090` | 小程式 API；公網部署放在 HTTPS 反向代理之後 |
| `MP_GATEWAY_HOOK_HOST` / `_PORT` | `127.0.0.1` / `8091` | SRS 回撥，只允許 SRS 訪問 |
| `MP_GATEWAY_LIVEKIT_HTTP_URL` | `http://127.0.0.1:7880` | LiveKit API 地址 |
| `MP_GATEWAY_LIVEKIT_API_KEY` / `_SECRET` | 必填 | 與後端一致；secret 至少 32 位 |
| `MP_GATEWAY_SRS_PUBLISH_BASE_URL` | `rtmp://127.0.0.1:1936/yudao-mp-gw` | Egress 推到 SRS 的內部地址；app 必須為閘道器專用的 `yudao-mp-gw` 或 `yudao-mp-gw-<字尾>`，否則拒絕啟動 |
| `MP_GATEWAY_SRS_PLAY_BASE_URL` | 同上 | 小程式拉流的外部地址，app 需與推流一致 |
| `MP_GATEWAY_POLL_INTERVAL_MS` | `2000` | 建議輪詢間隔，也是閘道器同步房間的間隔 |
| `MP_GATEWAY_LEASE_TTL_MS` | `20000` | 租約，至少 3 倍輪詢間隔；超時未查詢即釋放 |
| `MP_GATEWAY_MAX_SESSION_MS` | 2 小時 | 單會話最長存活，另受房間 Token `exp` 限制 |
| `MP_GATEWAY_MAX_SESSIONS` | `4` | 全域性會話數（每個 1 路 Ingress 轉碼） |
| `MP_GATEWAY_MAX_REMOTES_PER_SESSION` | `4` | 單會話最多拉取的遠端 |
| `MP_GATEWAY_MAX_EGRESS` | `8` | 全域性 Egress 路數 |
| `MP_GATEWAY_EGRESS_RETRY_MS` | `10000` | 單路 Egress 失敗後的冷卻 |
| `MP_GATEWAY_EGRESS_PUBLISH_TIMEOUT_MS` | `20000` | Egress 啟動後等待 SRS `on_publish` 的最長時間，超時停止並按 `failed` 冷卻重試 |
| `MP_GATEWAY_CLEANUP_RETRY_MS` | `5000` | 啟動回收失敗後的重試間隔 |
| `MP_GATEWAY_RELEASE_RETRY_MS` | `5000` | Ingress / Egress 釋放失敗後的重試間隔；確認釋放前繼續佔用配額 |
| `MP_GATEWAY_REQUEST_TIMEOUT_MS` | `10000` | 呼叫 LiveKit API 的超時 |
| `MP_GATEWAY_CLOCK_SKEW_SEC` | `30` | 驗證房間 Token `nbf` / `exp` 允許的時鐘偏差 |
| `MP_GATEWAY_EGRESS_WIDTH` / `HEIGHT` / `FRAMERATE` / `VIDEO_KBPS` / `AUDIO_KBPS` / `KEYFRAME_SEC` | 640 / 360 / 15 / 600 / 64 / 1 | Egress 編碼（H264 Baseline + AAC） |

上表是閘道器程序直接讀取的環境變數，自行執行 `node src/server.mjs` 時全部按此配置。使用本目錄 `docker-compose.yml` 時，閘道器容器的環境由 compose 組裝，`.env` 中的變數並非全部原樣轉發：

- **compose 固定、`.env` 不生效**：`MP_GATEWAY_API_PORT=8090`、`MP_GATEWAY_HOOK_HOST=127.0.0.1`、`MP_GATEWAY_HOOK_PORT=8091`、`MP_GATEWAY_LIVEKIT_HTTP_URL=http://127.0.0.1:7880`，與 `srs.conf` 及 compose 內各服務埠一一對應。
- **改名轉發**：LiveKit 憑據讀取 `.env` 的 `LIVEKIT_API_KEY` / `LIVEKIT_API_SECRET`（同時供 LiveKit、Ingress、Egress 使用），寫 `MP_GATEWAY_LIVEKIT_API_KEY` / `_SECRET` 不生效。
- **由 compose 變數拼出**：`MP_GATEWAY_SRS_PUBLISH_BASE_URL` 固定為 `rtmp://127.0.0.1:1936/<app>`，`MP_GATEWAY_SRS_PLAY_BASE_URL` 為 `rtmp://<MP_SRS_PLAY_PUBLIC_HOST>:1936/<app>`；`<app>` 取 `MP_GATEWAY_SRS_APP`（預設 `yudao-mp-gw`），`MP_SRS_PLAY_PUBLIC_HOST` 預設 `127.0.0.1`。
- **原樣轉發**：`MP_GATEWAY_ENABLED`（預設 `false`）、`MP_GATEWAY_API_HOST`（預設 `127.0.0.1`），以及從 `MP_GATEWAY_POLL_INTERVAL_MS` 到 Egress 編碼的其餘可調引數，未配置即用上表預設值（見 `.env.example`）。

## 5. 會話 API

所有響應 `Cache-Control: no-store`，錯誤體為 `{ "code": "...", "message": "..." }`。不支援 CORS（小程式 `uni.request` 不受 CORS 限制）。

### 5.1 建立會話 `POST /mp-rtc/sessions`

- 請求頭 `Authorization: Bearer <後端簽發的房間 Token>`；請求體可為空（上限 4KB）。**不得**攜帶後端登入 accessToken。
- 閘道器嚴格驗證：HS256 簽名、`iss` = apiKey、`exp` / `nbf`（允許 30 秒時鐘偏差）、`sub` 為數字 userId、`video.roomJoin` / `canPublish` / `canSubscribe` 為 `true`、非 hidden / recorder。房間與身份**只取自 Token**。
- 同一使用者在同一房間已有未釋放的會話或推流資源（含釋放中、建立中）時返回 `409 session_busy`，不會替換正在推流的會話：替換已進房的 Ingress 會觸發 `participant_left`，後端會據此結束私聊通話。原會話 `DELETE` 或租約到期、資源確認釋放後才能再次建立；若該房間 + 使用者存在建立結果未知的佔位，則需重啟閘道器才能再次建立（見第 7 節）。閘道器不會返回已有會話的憑證。

`201` 響應：

```json
{
  "sessionId": "32 位十六進位制",
  "sessionToken": "會話憑證，僅本會話後續請求使用",
  "userId": 1,
  "pushUrl": "rtmp://host:1935/x/<stream key>",
  "pollIntervalMs": 2000,
  "leaseTtlMs": 20000,
  "expiresAt": 1760000000000
}
```

錯誤：`401` Token 無效 / 過期，`403` 授權不足，`429` 會話數已滿，`502` LiveKit / Ingress 不可用或未配置 `ingress.rtmp_base_url`，`409` 同一使用者已有會話（`session_busy`）或會話在建立過程中被關閉（`session_closed`），`503` 閘道器正在退出（`shutting_down`）或啟動回收尚未完成（`cleanup_pending`）。建立過程中客戶端斷開，閘道器會立即釋放剛建立的資源。

### 5.2 查詢並續租 `GET /mp-rtc/sessions/{sessionId}`

請求頭 `Authorization: Bearer <sessionToken>`；會話不存在、已結束或憑證錯誤統一返回 `404`。

```json
{
  "sessionId": "...",
  "status": "active",
  "publishing": true,
  "remotes": [
    { "userId": 2, "state": "ready", "ready": true, "playUrl": "rtmp://host:1936/yudao-mp-gw/<stream>?token=<拉流憑證>", "hasAudio": true, "hasVideo": true, "videoVisible": true }
  ],
  "error": null,
  "leaseTtlMs": 20000,
  "pollIntervalMs": 2000,
  "expiresAt": 1760000000000
}
```

- `publishing`：小程式推流已作為 LiveKit 參與者進房（Ingress 參與者已有軌道）。
- `remotes[].state`：
  - `ready`：SRS 已收到該遠端的流，`playUrl` 可播放；只有此狀態下 `playUrl` 非空。
  - `starting`：Egress 啟動中。
  - `waiting`：遠端已進房，暫無可轉出的音影片軌道。
  - `overflow`：超出單會話路數上限，不會轉出。
  - `capacity`：全域性 Egress 已滿，空出後自動重試。
  - `failed`：Egress 啟動失敗、超過 `MP_GATEWAY_EGRESS_PUBLISH_TIMEOUT_MS` 仍未推到 SRS，或中途結束時冷卻後自動重試；建立結果未知（見「7. 生命週期與資源」）時不再為該遠端新建轉流，直到閘道器重啟。具體原因（`egress_failed` / `egress_no_media` / `egress_ended` / 建立結果未知）只記錄在閘道器日誌。
- 遠端媒體組合變化（如開始 / 結束螢幕共享）時會換新的流名與 `playUrl`，客戶端需按最新值重新播放。
- `error`：最近一次同步房間失敗為 `livekit_unavailable`，否則為 `null`。

### 5.3 結束會話 `DELETE /mp-rtc/sessions/{sessionId}`

請求頭同上，成功 `204`，釋放 Ingress 與全部 Egress。

### 5.4 健康檢查 `GET /healthz`

啟動回收完成後 `200 {"status":"ok"}`；完成前 `503 {"status":"cleanup_pending"}`。

## 6. SRS 權限驗證與憑證

- 每路 Egress 使用新的隨機流名、推流金鑰（`secret`）、拉流憑證（`token`）。推流金鑰與會話憑證只儲存摘要；拉流憑證需要在會話查詢中重新下發 `playUrl`，因此明文儲存在閘道器程序記憶體中，會話關閉或遠端流移除時隨之刪除。所有憑證都不落盤、不寫日誌。
- `on_publish`：只允許目前存活會話中對應流名 + 正確 `secret` 推流；`on_play`：只允許正確 `token` 播放；閘道器不可用時 SRS 拒絕。
- 日誌只記錄會話編號、房間、userId、資源編號，**不記錄**房間 Token、會話憑證、stream key、推拉流 URL；LiveKit API 出錯時只記錄方法、HTTP 狀態與 Twirp 錯誤碼，不記錄上游返回的錯誤原文。

## 7. 生命週期與資源

- 會話超過 `leaseTtlMs` 未查詢、到達 Token `exp` 或 `MP_GATEWAY_MAX_SESSION_MS`、房間被銷燬（曾進房之後）時自動釋放。
- 會話關閉或遠端流移除時立即撤銷推拉流授權與會話查詢；對應的 Ingress / Egress 刪除失敗時保留在記憶體待釋放列表中，按 `MP_GATEWAY_RELEASE_RETRY_MS` 重試（同時最多 4 個重試請求），**確認釋放前繼續計入會話數與 Egress 路數上限**，同一使用者也不能新建會話。
- 非同步建立 Ingress / Egress 期間會話被關閉或遠端已變化時，結果返回後立即轉入待釋放；建立中的資源同樣計入上限。
- `SIGINT` / `SIGTERM` 時拒絕新會話，關閉全部會話，等待進行中的建立返回並確認全部資源釋放後以 0 退出；15 秒內未能全部釋放則以非零狀態退出，剩餘資源由下次啟動回收或按 7.2 手動處理。
- **建立結果未知**：建立 Ingress / Egress 時超時、網路錯誤、HTTP 5xx（含反向代理 502 / 504），或成功響應缺少資源編號，LiveKit 側都可能已建好資源而閘道器拿不到編號。閘道器按 fail-closed 處理：該次建立作為佔位**永久計入**會話數 / Egress 路數上限，同一房間 + 使用者不能再新建會話（`409 session_busy`），發現結果未知後不再為對應遠端新建轉流，避免不斷疊加未知資源：若該遠端換軌後的新轉流在舊請求結果未知前已經啟動，則繼續按其真實狀態顯示和執行，否則顯示 `failed`；舊的未知佔位仍計入配額直到重啟。佔位只能**重啟閘道器**後由啟動回收（Ingress 按名稱字首、Egress 按專用 app）清除；存在佔位時閘道器退出以非零狀態結束。出現日誌「建立結果未知」後請擇機重啟閘道器。注意 LiveKit 在 Egress 容量不足時也可能返回 5xx，同樣會被保守佔位、需要重啟恢復，這是試驗階段的取捨；4xx 等明確拒絕的失敗按未建立處理，沿用冷卻重試。
- **單例項限制**：會話儲存在記憶體，多例項共用同一 LiveKit 會互相清理，暫不支援。

### 7.1 啟動回收與專用 SRS app

- LiveKit 返回的 EgressInfo 會把 RTMP 地址最後一段（流名 + 查詢引數）脫敏為 `{首 3 位...末 3 位}`，例如 `rtmp://127.0.0.1:1936/yudao-mp-gw/{yud...xyz}`，只有 scheme / host / port / app 可信。因此**閘道器用專用 app 標識歸屬**：`yudao-mp-gw`（或 `yudao-mp-gw-<字尾>`）只能給閘道器使用。
- 閘道器啟動後先回收殘留：刪除名稱字首為 `yudao-mp-gw-` 的 Ingress；停止輸出地址為「`MP_GATEWAY_SRS_PUBLISH_BASE_URL`/單段流名」且流名為完整閘道器流名或 `{yud...xxx}` 脫敏形式的活躍 Egress。其它 app（如 `live`）下的 Egress 不受影響。
- 回收任一步失敗都會按 `MP_GATEWAY_CLEANUP_RETRY_MS` 後台重試；完成前 `/healthz` 與建立會話返回 `503 cleanup_pending`，避免舊殘留與新會話並存。
- `srs.conf` 的 HTTP 回撥對整個 vhost 生效，閘道器會拒絕非專用 app 與未知流名的推流 / 播放，所以 SRS 需**獨佔一個例項或 vhost**，不要與其它直播業務共用。
- 已經建立的 RTMP 連線不會因閘道器重啟而重新權限驗證；殘留 Egress 停止後其推流斷開，播放端隨之斷流。

### 7.2 無法自動回收時的手動恢復

LiveKit 長時間不可用、回收一直失敗時，閘道器會持續返回 `cleanup_pending`，不會自行放行。恢復步驟：

1. `docker compose stop mp-gateway`；
2. 透過 LiveKit API（`ListIngress`）刪除名稱字首為 `yudao-mp-gw-` 的 Ingress；
3. 透過 `ListEgress`（active）停止輸出地址以 `MP_GATEWAY_SRS_PUBLISH_BASE_URL/` 開頭的 Egress；
4. `docker compose restart srs`，斷開 SRS 上殘留的推流與播放連線；
5. `docker compose start mp-gateway`，確認 `/healthz` 返回 `ok`。
- 成本估算（LiveKit 官方 CPU 估值）：每個小程式會話 1 路 RTMP Ingress 轉碼約 2 核，每個遠端 1 路 Track Composite Egress 約 2 核。1 對 1 小程式通話約 4 核，Egress 超出 CPU 餘量會被 LiveKit 拒絕並如實返回 `failed`。

## 8. 已知限制與待驗證點

- **延遲**：RTMP 推流 + Ingress 轉碼 + Egress 轉碼 + RTMP 拉流，秒級延遲，不適合對實時性要求高的場景。
- **回聲**：小程式 live-pusher 與 live-player 是兩個獨立元件，系統回聲消除效果未驗證，試驗階段建議戴耳機。
- **靜音狀態**：小程式關閉攝像頭或麥克風時，Ingress 推流仍在，PC / App 看到的是黑屏或靜音畫面，而不是 LiveKit 的 muted 狀態。
- **後台 / 斷網**：小程式進入後台或 RTMP 網路斷開（live-pusher 內部重連耗盡，狀態碼 -1307）時推流中斷，Ingress 參與者離房，1 對 1 通話會由後端 webhook 結束；小程式端也會在推流丟失超過時限後結束本次通話。不支援無縫恢復，需要重新發起。
- **螢幕共享轉出**：本地真實媒體驗證中出現過螢幕共享的 Track Composite Egress 處於 `EGRESS_ACTIVE` 但始終未推到 SRS 的情況（攝像頭轉出正常），根因待排查；閘道器只做啟動超時與 `failed` 如實返回，不靜默回退攝像頭。
- 本地真實媒體驗證（FFmpeg 模擬推流 + H5，非微信原生元件）已觀察到 Egress 地址中的 `?secret=` 原樣傳給 SRS 並透過回撥驗證。
- **待真實執行驗證**：純音訊 Track Composite 推 RTMP；live-player 拉帶 `?token=` 的 RTMP 地址；Ingress 對 live-pusher RTC 模式碼流的相容性。

## 9. 真機要求

- 小程式主體為企業，類目在 live-pusher / live-player 支援範圍內，並在小程式後台「開發 → 開發管理 → 介面設定」開通「實時播放音影片流」「實時錄製音影片流」。
- 閘道器 API 部署在 HTTPS 域名後，並加入小程式「request 合法域名」。
- 手機可達的地址：Ingress RTMP（`MP_INGRESS_RTMP_PUBLIC_HOST:1935`）、SRS（`MP_SRS_PLAY_PUBLIC_HOST:1936`，需把 `srs.conf` 的 `listen` 改為對外地址）；PC / H5 / App 照常需要訪問 LiveKit 信令與媒體埠（`MP_LIVEKIT_BIND_ADDRESS`、`MP_LIVEKIT_NODE_IP`）。
- 開發者工具不支援 live-pusher 推流，必須真機除錯。
