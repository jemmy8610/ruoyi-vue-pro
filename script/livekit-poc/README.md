# LiveKit Server PoC

最小可用的 LiveKit Server 自部署驗證環境，用於零期 PoC。

## 啟動

```bash
cd tools/livekit-poc
docker compose up -d
bash verify.sh
```

## 埠

- 7880：HTTP / WebSocket 信令；
- 7881：WebRTC TCP fallback；
- 7882/UDP：WebRTC 媒體；
- macOS / Windows：目前 `docker-compose.yml` 走埠對映模式，`rtc.node_ip` 使用 `127.0.0.1` 讓瀏覽器存取對映後的媒體埠，webhook URL 用 `host.docker.internal:48080` 讓容器訪問到宿主機 yudao 後端；
- macOS 上 host network（`network_mode: host`）需要 Docker Desktop 4.34+ 並在 Settings → Resources → Network 勾選「Enable host networking」，老版本靜默失敗（容器跑得起來但埠完全不通）；
- Linux：可以把 `docker-compose.yml` 改成 `network_mode: host` + 刪 `ports:` 段，並把 `livekit.yaml` 的 webhook URL 改為 `http://127.0.0.1:48080/admin-api/im/livekit/webhook`。

## 憑據 (僅 PoC，勿用於生產)

- `LIVEKIT_KEYS=devkey: secret-poc-key-min-32-chars-required-here`
- API Key：`devkey`
- API Secret：`secret-poc-key-min-32-chars-required-here`

生產環境必須改用強隨機 secret，並透過 `--config /etc/livekit.yaml` 載入。

## 瀏覽器聯調

`verify.sh` 跑完會輸出一個 `meet.livekit.io` 連結，用兩個瀏覽器（或兩臺機器）開啟同一連結即可看到對方畫面。
