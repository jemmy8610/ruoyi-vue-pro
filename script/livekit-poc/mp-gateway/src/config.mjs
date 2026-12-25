// 小程式 RTMP 閘道器配置：全部來自環境變數；金鑰只儲存在記憶體中，不列印、不回顯

/**
 * 閘道器專用 SRS app 名稱空間
 * <p>
 * LiveKit 返回的 EgressInfo 會把 RTMP 地址最後一段（流名與查詢引數）脫敏，只剩 scheme / host / port / app 可信，
 * 啟動回收據此識別本閘道器的殘留 Egress，因此該 app 只能給閘道器使用
 */
export const GATEWAY_SRS_APP_PATTERN = /^yudao-mp-gw(?:-[\w-]+)?$/

/**
 * 讀取整數配置
 *
 * @param {Record<string, string | undefined>} env 環境變數
 * @param {string} name 變數名
 * @param {number} fallback 預設值
 * @param {number} min 最小值
 * @param {number} max 最大值
 * @returns {number} 配置值
 */
function readInt(env, name, fallback, min, max) {
  const raw = env[name]
  if (raw === undefined || raw === '') {
    return fallback
  }
  const value = Number(raw)
  if (!Number.isInteger(value) || value < min || value > max) {
    throw new Error(`${name} 需為 ${min}~${max} 的整數`)
  }
  return value
}

/**
 * 讀取 URL 配置並驗證協議
 *
 * @param {Record<string, string | undefined>} env 環境變數
 * @param {string} name 變數名
 * @param {string} fallback 預設值
 * @param {string[]} protocols 允許的協議，如 ['http:']
 * @returns {string} 去掉末尾斜槓的 URL
 */
function readUrl(env, name, fallback, protocols) {
  const raw = env[name] || fallback
  let url
  try {
    url = new URL(raw)
  } catch {
    throw new Error(`${name} 不是合法 URL`)
  }
  if (!protocols.includes(url.protocol) || url.search || url.hash || url.username || url.password) {
    throw new Error(`${name} 僅支援 ${protocols.join('/')} 且不能帶查詢引數或帳號`)
  }
  return raw.replace(/\/+$/, '')
}

/**
 * 讀取必填字串配置
 *
 * @param {Record<string, string | undefined>} env 環境變數
 * @param {string} name 變數名
 * @param {number} minLength 最小長度
 * @returns {string} 配置值
 */
function readRequired(env, name, minLength) {
  const value = env[name]
  if (!value || value.length < minLength) {
    throw new Error(`${name} 未配置或長度不足 ${minLength}`)
  }
  return value
}

/**
 * 載入閘道器配置；未顯式開啟時拒絕啟動
 *
 * @param {Record<string, string | undefined>} env 環境變數
 * @returns {Readonly<Record<string, any>>} 只讀配置
 */
export function loadConfig(env = process.env) {
  if (env.MP_GATEWAY_ENABLED !== 'true') {
    throw new Error('MP_GATEWAY_ENABLED 未設定為 true：小程式閘道器為預設關閉的試驗功能')
  }
  const srsPublishBaseUrl = readUrl(env, 'MP_GATEWAY_SRS_PUBLISH_BASE_URL', 'rtmp://127.0.0.1:1936/yudao-mp-gw', ['rtmp:'])
  const srsPlayBaseUrl = readUrl(env, 'MP_GATEWAY_SRS_PLAY_BASE_URL', 'rtmp://127.0.0.1:1936/yudao-mp-gw', ['rtmp:'])
  const srsApp = new URL(srsPublishBaseUrl).pathname.replace(/^\/+/, '')
  if (!GATEWAY_SRS_APP_PATTERN.test(srsApp) || new URL(srsPlayBaseUrl).pathname.replace(/^\/+/, '') !== srsApp) {
    throw new Error('MP_GATEWAY_SRS_PUBLISH_BASE_URL 與 MP_GATEWAY_SRS_PLAY_BASE_URL 需使用同一個閘道器專用 app（yudao-mp-gw 或 yudao-mp-gw-<字尾>）')
  }
  const pollIntervalMs = readInt(env, 'MP_GATEWAY_POLL_INTERVAL_MS', 2000, 500, 10000)
  return Object.freeze({
    apiHost: env.MP_GATEWAY_API_HOST || '127.0.0.1', // 小程式 API 監聽地址；公網部署放在 HTTPS 反向代理之後
    apiPort: readInt(env, 'MP_GATEWAY_API_PORT', 8090, 1, 65535), // 小程式 API 埠
    hookHost: env.MP_GATEWAY_HOOK_HOST || '127.0.0.1', // SRS 回撥監聽地址，只允許 SRS 訪問
    hookPort: readInt(env, 'MP_GATEWAY_HOOK_PORT', 8091, 1, 65535), // SRS 回撥埠
    livekitHttpUrl: readUrl(env, 'MP_GATEWAY_LIVEKIT_HTTP_URL', 'http://127.0.0.1:7880', ['http:', 'https:']), // LiveKit Server API 地址，只取自部署配置
    apiKey: readRequired(env, 'MP_GATEWAY_LIVEKIT_API_KEY', 1), // 與後端簽發房間 Token 的 apiKey 一致
    apiSecret: readRequired(env, 'MP_GATEWAY_LIVEKIT_API_SECRET', 32), // 與後端簽發房間 Token 的 apiSecret 一致
    srsPublishBaseUrl, // Egress 推流到 SRS 的內部地址
    srsPlayBaseUrl, // 小程式 live-player 拉流的外部地址
    srsApp, // SRS app 名，回撥時驗證
    pollIntervalMs, // 建議小程式輪詢間隔
    syncIntervalMs: pollIntervalMs, // 閘道器同步房間成員的間隔
    leaseTtlMs: readInt(env, 'MP_GATEWAY_LEASE_TTL_MS', 20000, pollIntervalMs * 3, 120000), // 會話租約：超過該時間未輪詢即釋放
    maxSessionMs: readInt(env, 'MP_GATEWAY_MAX_SESSION_MS', 2 * 60 * 60 * 1000, 60000, 24 * 60 * 60 * 1000), // 單會話最長存活時間
    maxSessions: readInt(env, 'MP_GATEWAY_MAX_SESSIONS', 4, 1, 100), // 全域性最大小程式會話數（每個會話 1 路 Ingress 轉碼）
    maxRemotesPerSession: readInt(env, 'MP_GATEWAY_MAX_REMOTES_PER_SESSION', 4, 1, 16), // 單會話最多拉取的遠端路數
    maxEgress: readInt(env, 'MP_GATEWAY_MAX_EGRESS', 8, 1, 200), // 全域性最大 Egress 路數
    egressRetryMs: readInt(env, 'MP_GATEWAY_EGRESS_RETRY_MS', 10000, 1000, 120000), // 單路 Egress 失敗後的冷卻時間
    egressPublishTimeoutMs: readInt(env, 'MP_GATEWAY_EGRESS_PUBLISH_TIMEOUT_MS', 20000, 5000, 120000), // Egress 啟動後等待 SRS on_publish 的最長時間
    cleanupRetryMs: readInt(env, 'MP_GATEWAY_CLEANUP_RETRY_MS', 5000, 1000, 60000), // 啟動回收失敗後的重試間隔
    releaseRetryMs: readInt(env, 'MP_GATEWAY_RELEASE_RETRY_MS', 5000, 1000, 60000), // Ingress / Egress 釋放失敗後的重試間隔；確認釋放前繼續佔用配額
    requestTimeoutMs: readInt(env, 'MP_GATEWAY_REQUEST_TIMEOUT_MS', 10000, 1000, 60000), // 呼叫 LiveKit API 超時
    clockSkewSec: readInt(env, 'MP_GATEWAY_CLOCK_SKEW_SEC', 30, 0, 300), // 驗證 nbf / exp 允許的時鐘偏差
    egressEncoding: Object.freeze({ // live-player 相容的 H264 Baseline + AAC 編碼引數
      width: readInt(env, 'MP_GATEWAY_EGRESS_WIDTH', 640, 160, 1920),
      height: readInt(env, 'MP_GATEWAY_EGRESS_HEIGHT', 360, 120, 1080),
      framerate: readInt(env, 'MP_GATEWAY_EGRESS_FRAMERATE', 15, 5, 30),
      videoBitrate: readInt(env, 'MP_GATEWAY_EGRESS_VIDEO_KBPS', 600, 100, 4000),
      audioBitrate: readInt(env, 'MP_GATEWAY_EGRESS_AUDIO_KBPS', 64, 16, 256),
      keyFrameInterval: readInt(env, 'MP_GATEWAY_EGRESS_KEYFRAME_SEC', 1, 1, 10),
    }),
  })
}
