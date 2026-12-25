// 小程式 RTMP 閘道器入口：對小程式提供會話 API，對 SRS 提供推拉流權限驗證回撥（兩個埠分開監聽）
import { createServer } from 'node:http'
import { loadConfig } from './config.mjs'
import { TokenError, verifyRoomToken } from './jwt.mjs'
import { createLiveKitApi } from './livekit-api.mjs'
import { GatewayError, createSessionManager } from './session-manager.mjs'

const MAX_BODY_BYTES = 4096 // 請求體上限；會話 API 與 SRS 回撥都只有很小的 JSON
const SHUTDOWN_TIMEOUT_MS = 15000 // 退出時等待資源釋放的最長時間
const SESSION_PATH_PATTERN = /^\/mp-rtc\/sessions\/([^/]+)$/ // 單個會話路徑

let orphansCleaned = false // 啟動回收是否已完成；完成前拒絕建立會話，避免舊殘留與新會話並存

/** 日誌：只輸出事件與編號，呼叫方不得傳入 Token、stream key、帶憑證的 URL */
const logger = {
  /**
   * @param {string} message 事件
   * @param {Record<string, unknown>} [fields] 附加欄位
   */
  info(message, fields = {}) {
    console.log(JSON.stringify({ time: new Date().toISOString(), level: 'info', message, ...fields }))
  },
  /**
   * @param {string} message 事件
   * @param {Record<string, unknown>} [fields] 附加欄位
   */
  warn(message, fields = {}) {
    console.warn(JSON.stringify({ time: new Date().toISOString(), level: 'warn', message, ...fields }))
  },
}

/**
 * 寫 JSON 響應
 *
 * @param {import('node:http').ServerResponse} res 響應
 * @param {number} status 狀態碼
 * @param {unknown} [body] 響應體；為空時不寫 body
 */
function sendJson(res, status, body) {
  if (res.headersSent) {
    return
  }
  const headers = { 'Cache-Control': 'no-store' }
  if (body === undefined) {
    res.writeHead(status, headers).end()
    return
  }
  res.writeHead(status, { ...headers, 'Content-Type': 'application/json; charset=utf-8' }).end(JSON.stringify(body))
}

/**
 * 讀取 JSON 請求體
 *
 * @param {import('node:http').IncomingMessage} req 請求
 * @returns {Promise<Record<string, any>>} 請求體；空 body 返回空物件
 */
async function readJson(req) {
  const chunks = []
  let size = 0
  for await (const chunk of req) {
    size += chunk.length
    if (size > MAX_BODY_BYTES) {
      throw new GatewayError(413, 'body_too_large', '請求體過大')
    }
    chunks.push(chunk)
  }
  if (size === 0) {
    return {}
  }
  try {
    const value = JSON.parse(Buffer.concat(chunks).toString('utf8'))
    return value && typeof value === 'object' ? value : {}
  } catch {
    throw new GatewayError(400, 'invalid_json', '請求體不是合法 JSON')
  }
}

/**
 * 讀取 Bearer 憑證
 *
 * @param {import('node:http').IncomingMessage} req 請求
 * @returns {string | undefined} 憑證
 */
function readBearer(req) {
  const header = req.headers.authorization
  return typeof header === 'string' && header.startsWith('Bearer ') ? header.slice(7).trim() : undefined
}

/**
 * 錯誤轉響應；未知錯誤不回顯細節
 *
 * @param {import('node:http').ServerResponse} res 響應
 * @param {unknown} error 錯誤
 */
function sendError(res, error) {
  if (error instanceof GatewayError || error instanceof TokenError) {
    sendJson(res, error.status, { code: error.code, message: error.message })
    return
  }
  logger.warn('請求處理失敗', { error: error instanceof Error ? error.message : String(error) })
  sendJson(res, 500, { code: 'internal_error', message: '閘道器內部錯誤' })
}

/**
 * 處理小程式會話 API
 *
 * @param {Readonly<Record<string, any>>} config 閘道器配置
 * @param {ReturnType<typeof createSessionManager>} manager 會話管理器
 * @param {import('node:http').IncomingMessage} req 請求
 * @param {import('node:http').ServerResponse} res 響應
 * @returns {Promise<void>}
 */
async function handleApi(config, manager, req, res) {
  const { pathname } = new URL(req.url || '/', 'http://gateway')
  if (req.method === 'GET' && pathname === '/healthz') {
    sendJson(res, orphansCleaned ? 200 : 503, { status: orphansCleaned ? 'ok' : 'cleanup_pending' })
    return
  }
  if (req.method === 'POST' && pathname === '/mp-rtc/sessions') {
    if (!orphansCleaned) {
      throw new GatewayError(503, 'cleanup_pending', '閘道器正在回收上次殘留的推流資源，請稍後再試')
    }
    await readJson(req)
    const claims = verifyRoomToken(readBearer(req), config)
    const { session, sessionToken } = await manager.createSession(claims)
    // 小程式在建立過程中斷開（頁面關閉、超時）：響應無人接收，立即釋放剛建立的資源
    if (res.destroyed || !res.socket || res.socket.destroyed) {
      await manager.closeSession(session, 'client_aborted')
      return
    }
    sendJson(res, 201, {
      sessionId: session.id,
      sessionToken,
      userId: Number(session.identity),
      pushUrl: session.pushUrl,
      pollIntervalMs: config.pollIntervalMs,
      leaseTtlMs: config.leaseTtlMs,
      expiresAt: session.expiresAt,
    })
    return
  }
  const matched = SESSION_PATH_PATTERN.exec(pathname)
  if (matched && (req.method === 'GET' || req.method === 'DELETE')) {
    const session = manager.authorize(matched[1], readBearer(req))
    if (req.method === 'GET') {
      sendJson(res, 200, manager.touch(session))
      return
    }
    await manager.closeSession(session, 'client_closed')
    sendJson(res, 204)
    return
  }
  sendJson(res, 404, { code: 'not_found', message: '介面不存在' })
}

/**
 * 處理 SRS HTTP 回撥；返回 code 0 允許，其它拒絕
 *
 * @param {ReturnType<typeof createSessionManager>} manager 會話管理器
 * @param {import('node:http').IncomingMessage} req 請求
 * @param {import('node:http').ServerResponse} res 響應
 * @returns {Promise<void>}
 */
async function handleHook(manager, req, res) {
  const { pathname } = new URL(req.url || '/', 'http://gateway')
  if (req.method !== 'POST') {
    sendJson(res, 404, { code: 404 })
    return
  }
  const hook = await readJson(req)
  let allowed = false
  if (pathname === '/srs/hooks/on_publish') {
    allowed = manager.authorizePublish(hook)
  } else if (pathname === '/srs/hooks/on_play') {
    allowed = manager.authorizePlay(hook)
  } else if (pathname === '/srs/hooks/on_unpublish') {
    manager.handleUnpublish(hook)
    allowed = true
  } else {
    sendJson(res, 404, { code: 404 })
    return
  }
  if (!allowed) {
    logger.warn('SRS 權限驗證拒絕', { action: pathname.slice('/srs/hooks/'.length) })
  }
  sendJson(res, allowed ? 200 : 403, { code: allowed ? 0 : 403 })
}

/**
 * 啟動 HTTP 服務
 *
 * @param {import('node:http').Server} server 服務
 * @param {string} host 監聽地址
 * @param {number} port 埠
 * @returns {Promise<void>}
 */
function listen(server, host, port) {
  return new Promise((resolve, reject) => {
    server.once('error', reject)
    server.listen(port, host, () => {
      server.off('error', reject)
      resolve()
    })
  })
}

/** 啟動閘道器 */
async function main() {
  const config = loadConfig()
  const liveKit = createLiveKitApi(config)
  const manager = createSessionManager(config, liveKit, logger)
  let stopping = false // 是否已開始退出
  let cleanupTimer // 啟動回收重試定時器
  let cleanupTask // 正在執行的啟動回收；退出時等待其結束

  /** 發起一次啟動回收；退出後不再發起 */
  function scheduleCleanup() {
    cleanupTimer = undefined
    if (stopping) {
      return
    }
    cleanupTask = runCleanup().finally(() => {
      cleanupTask = undefined
    })
  }

  /** 啟動回收：失敗後按間隔重試，直到成功或閘道器退出 */
  async function runCleanup() {
    try {
      await manager.cleanupOrphans()
      orphansCleaned = true
    } catch (error) {
      logger.warn(stopping ? '殘留資源回收失敗，閘道器退出中不再重試' : '殘留資源回收失敗，稍後重試；完成前拒絕建立會話',
        { error: error.message })
      if (!stopping) {
        cleanupTimer = setTimeout(scheduleCleanup, config.cleanupRetryMs)
      }
    }
  }

  const apiServer = createServer((req, res) => {
    handleApi(config, manager, req, res).catch(error => sendError(res, error))
  })
  const hookServer = createServer((req, res) => {
    handleHook(manager, req, res).catch(error => sendError(res, error))
  })
  apiServer.requestTimeout = config.requestTimeoutMs * 3
  hookServer.requestTimeout = config.requestTimeoutMs
  await listen(apiServer, config.apiHost, config.apiPort)
  await listen(hookServer, config.hookHost, config.hookPort)
  scheduleCleanup()
  logger.info('小程式閘道器已啟動（試驗功能）', {
    api: `${config.apiHost}:${config.apiPort}`,
    hook: `${config.hookHost}:${config.hookPort}`,
    livekit: config.livekitHttpUrl,
    maxSessions: config.maxSessions,
    maxEgress: config.maxEgress,
  })

  /**
   * 退出：停止接收請求並釋放全部 Ingress / Egress
   *
   * @param {string} signal 訊號名
   */
  const stop = (signal) => {
    if (stopping) {
      return
    }
    stopping = true
    clearTimeout(cleanupTimer)
    logger.info('閘道器退出中', { signal })
    apiServer.close()
    const timer = setTimeout(() => process.exit(1), SHUTDOWN_TIMEOUT_MS)
    // 先等待進行中的啟動回收（runCleanup 自身不會拒絕），再釋放會話資源；啟動回收未完成時殘留資源未確認，不能報告正常退出
    Promise.resolve(cleanupTask).then(() => manager.shutdown()).then(() => {
      if (!orphansCleaned) {
        logger.warn('閘道器退出時啟動殘留資源回收未完成')
        return 1
      }
      return 0
    }, (error) => {
      logger.warn('閘道器退出時仍有資源未確認釋放', { error: error.message })
      return 1
    }).then((code) => {
      clearTimeout(timer)
      hookServer.close()
      process.exit(code)
    })
  }
  process.on('SIGINT', () => stop('SIGINT'))
  process.on('SIGTERM', () => stop('SIGTERM'))
}

main().catch((error) => {
  logger.warn('閘道器啟動失敗', { error: error.message })
  process.exit(1)
})
