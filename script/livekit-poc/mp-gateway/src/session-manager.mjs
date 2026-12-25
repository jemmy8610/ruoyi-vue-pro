// 小程式閘道器會話：1 路 Ingress 接收小程式推流 + 每個遠端參與者 1 路 Track Composite Egress 推到 SRS
import { createHash, randomBytes, timingSafeEqual } from 'node:crypto'
import { setTimeout as delay } from 'node:timers/promises'
import { GATEWAY_SRS_APP_PATTERN } from './config.mjs'
import { LiveKitApiError } from './livekit-api.mjs'

const RESOURCE_PREFIX = 'yudao-mp-gw-' // 閘道器建立的 Ingress 名稱字首；單例項啟動時據此回收殘留
const USER_IDENTITY_PATTERN = /^[1-9]\d{0,18}$/ // 業務參與者 identity：數字 userId
const EXCLUDED_KINDS = new Set(['EGRESS', 'AGENT', 'SIP']) // 非業務參與者型別；其它小程式成員的 INGRESS 屬於業務參與者
const EGRESS_LIST_GRACE_MS = 10000 // 新建 Egress 在活躍列表中可見前的寬限期
const SESSION_ID_PATTERN = /^[0-9a-f]{32}$/ // 會話編號格式
const STREAM_PREFIX = 'yudaompgw_' // 閘道器推往 SRS 的流名字首
const STREAM_NAME_PATTERN = /^yudaompgw_[0-9a-f]{12}_[1-9]\d{0,18}_[0-9a-f]{16}$/ // 閘道器流名完整格式
const RELEASE_CONCURRENCY = 4 // 定期重試時同時進行的釋放嘗試上限
const SHUTDOWN_RELEASE_RETRY_MS = 500 // 退出時釋放失敗後的重試間隔；整體時長由入口的退出超時兜底
const REDACTED_STREAM_PATTERN = /^\{yud\.\.\.[\w-]{3}\}$/ // LiveKit 脫敏後的閘道器流名：首 3 位 + ... + 末 3 位（末位來自推流金鑰）

/** 閘道器業務錯誤；status 為返回給客戶端的 HTTP 狀態碼 */
export class GatewayError extends Error {
  /**
   * @param {number} status HTTP 狀態碼
   * @param {string} code 錯誤碼
   * @param {string} message 錯誤說明
   */
  constructor(status, code, message) {
    super(message)
    this.status = status
    this.code = code
  }
}

/**
 * 計算 SHA-256 摘要；會話憑證、推拉流金鑰只儲存摘要用於比對
 *
 * @param {string} value 原文
 * @returns {Buffer} 摘要
 */
function digest(value) {
  return createHash('sha256').update(value).digest()
}

/**
 * 常量時間比較憑證
 *
 * @param {unknown} value 待驗證原文
 * @param {Buffer} expectedDigest 期望摘要
 * @returns {boolean} 是否一致
 */
function matches(value, expectedDigest) {
  return typeof value === 'string' && value.length > 0 && timingSafeEqual(digest(value), expectedDigest)
}

/**
 * 是否為業務參與者：數字 userId、非 Egress 等內部參與者、未斷開
 *
 * @param {{ identity: string, kind: string, state: string }} participant 參與者
 * @returns {boolean} 是否業務參與者
 */
function isBusinessParticipant(participant) {
  return USER_IDENTITY_PATTERN.test(participant.identity)
    && !EXCLUDED_KINDS.has(participant.kind)
    && participant.state !== 'DISCONNECTED'
}

/**
 * 選擇遠端參與者要轉出的媒體：影片螢幕共享優先、攝像頭回退；音訊取麥克風
 * <p>
 * 攝像頭靜音不更換 Egress，只回傳 videoVisible，避免反覆重建推流
 *
 * @param {{ tracks: Array<{ sid: string, type: string, source: string, muted: boolean }> }} participant 參與者
 * @returns {{ audioSid?: string, videoSid?: string, videoSource?: string, videoVisible: boolean }} 媒體選擇
 */
function pickMedia(participant) {
  const screenShare = participant.tracks.find(track => track.type === 'VIDEO' && track.source === 'SCREEN_SHARE' && !track.muted)
  const camera = participant.tracks.find(track => track.type === 'VIDEO' && (track.source === 'CAMERA' || track.source === 'UNKNOWN'))
  const video = screenShare || camera
  const audio = participant.tracks.find(track => track.type === 'AUDIO' && (track.source === 'MICROPHONE' || track.source === 'UNKNOWN'))
  return {
    audioSid: audio?.sid,
    videoSid: video?.sid,
    videoSource: video?.source,
    videoVisible: !!video && !video.muted,
  }
}

/**
 * 建立呼叫的結果是否未知：超時、網路錯誤、HTTP 5xx（含代理 502 / 504 與響應缺少資源編號）時，
 * 請求可能已被 LiveKit 受理、資源已建但編號丟失
 * <p>
 * 4xx 等明確拒絕的失敗按未建立處理，沿用冷卻重試
 *
 * @param {unknown} error 錯誤
 * @returns {boolean} 是否結果未知
 */
function isAmbiguousCreateError(error) {
  return error instanceof LiveKitApiError && (error.status === 0 || error.status >= 500)
}

/**
 * 解析 SRS 回撥中的查詢引數
 *
 * @param {unknown} param 如 "?token=xxx"
 * @returns {URLSearchParams} 引數
 */
function parseHookParam(param) {
  return new URLSearchParams(typeof param === 'string' ? param.replace(/^\?/, '') : '')
}

/**
 * 建立會話管理器（單例項）
 *
 * @param {Readonly<Record<string, any>>} config 閘道器配置
 * @param {ReturnType<import('./livekit-api.mjs').createLiveKitApi>} liveKit LiveKit API
 * @param {{ info: Function, warn: Function }} logger 日誌；只記錄編號與房間，不記錄憑證
 * @returns {Record<string, Function>} 會話管理方法
 */
export function createSessionManager(config, liveKit, logger) {
  const sessions = new Map() // 會話編號 -> 會話
  const sessionsByUser = new Map() // 房間 + identity -> 會話；同一使用者同一房間只允許一份會話
  const streams = new Map() // SRS 流名 -> { session, entry }；會話關閉或遠端移除時立即刪除，撤銷推拉流授權
  const pendingReleases = new Map() // 「型別:資源編號」-> 待確認釋放的 Ingress / Egress；釋放成功前持續佔用配額並定期重試
  const inflightCreates = new Set() // 進行中的 Ingress / Egress 建立；結果返回前佔用配額，退出時等待其完成
  const unknownCreates = new Set() // 結果未知的建立（超時 / 網路錯誤）；資源可能已在 LiveKit 側存在，程序內永久佔用配額與使用者維度，只能重啟後由啟動回收清理
  let shuttingDown = false // 是否正在退出
  const reaper = setInterval(reapSessions, 1000) // 租約、Token 過期掃描與釋放重試

  /**
   * 會話的使用者維度鍵
   *
   * @param {{ room: string, identity: string }} value 會話或授權
   * @returns {string} 鍵
   */
  function userKey(value) {
    return `${value.room}\n${value.identity}`
  }

  /**
   * 目前佔用的 Ingress 數：存活會話 + 待確認釋放 + 歸屬已失效但仍在建立中 + 結果未知的 Ingress
   *
   * @returns {number} 數量
   */
  function countIngress() {
    let count = sessions.size
    pendingReleases.forEach((item) => {
      if (item.kind === 'ingress') {
        count++
      }
    })
    inflightCreates.forEach((item) => {
      if (item.kind === 'ingress' && !item.isCurrent()) {
        count++
      }
    })
    unknownCreates.forEach((item) => {
      if (item.kind === 'ingress') {
        count++
      }
    })
    return count
  }

  /**
   * 目前佔用的 Egress 路數：存活會話中的遠端流（含啟動中）+ 待確認釋放 + 歸屬已失效但仍在建立中 + 結果未知的 Egress
   *
   * @returns {number} 路數
   */
  function countEgress() {
    let count = 0
    sessions.forEach((session) => {
      count += session.remotes.size
    })
    pendingReleases.forEach((item) => {
      if (item.kind === 'egress') {
        count++
      }
    })
    inflightCreates.forEach((item) => {
      if (item.kind === 'egress' && !item.isCurrent()) {
        count++
      }
    })
    unknownCreates.forEach((item) => {
      if (item.kind === 'egress') {
        count++
      }
    })
    return count
  }

  /**
   * 同一房間 + identity 是否仍有未釋放的會話或推流資源（含釋放中、建立中、結果未知）
   *
   * @param {string} key 使用者維度鍵
   * @returns {boolean} 是否佔用
   */
  function isUserBusy(key) {
    if (sessionsByUser.has(key)) {
      return true
    }
    for (const item of pendingReleases.values()) {
      if (item.ownerKey === key) {
        return true
      }
    }
    for (const item of inflightCreates) {
      if (item.ownerKey === key) {
        return true
      }
    }
    for (const item of unknownCreates) {
      if (item.ownerKey === key) {
        return true
      }
    }
    return false
  }

  /**
   * 嘗試釋放一個待釋放資源；同一資源同時只有一次嘗試，成功後移出待釋放列表，失敗則等待下次重試
   *
   * @param {{ kind: 'ingress' | 'egress', id: string, attempt?: Promise<boolean>, nextAt: number }} item 待釋放資源
   * @returns {Promise<boolean>} 是否已確認釋放
   */
  function attemptRelease(item) {
    if (item.attempt) {
      return item.attempt
    }
    const key = `${item.kind}:${item.id}`
    const attempt = (item.kind === 'ingress' ? liveKit.deleteIngress(item.id) : liveKit.stopEgress(item.id))
      .then(() => {
        if (pendingReleases.get(key) === item) {
          pendingReleases.delete(key)
        }
        return true
      }, (error) => {
        item.nextAt = Date.now() + config.releaseRetryMs
        logger.warn('資源釋放失敗，稍後重試', { kind: item.kind, id: item.id, error: error.message })
        return false
      })
      .finally(() => {
        if (item.attempt === attempt) {
          item.attempt = undefined
        }
      })
    item.attempt = attempt
    return attempt
  }

  /**
   * 登記並立即釋放資源；釋放確認前資源保留在待釋放列表中，繼續佔用配額
   *
   * @param {{ kind: 'ingress' | 'egress', id: string, ownerKey?: string }} resource 資源；Ingress 帶使用者維度鍵
   * @returns {Promise<boolean>} 首次嘗試是否已確認釋放
   */
  function releaseResource(resource) {
    const key = `${resource.kind}:${resource.id}`
    let item = pendingReleases.get(key)
    if (!item) {
      item = { ...resource, attempt: undefined, nextAt: 0 }
      pendingReleases.set(key, item)
    }
    return attemptRelease(item)
  }

  /**
   * 重試到期的待釋放資源，同時進行的釋放嘗試不超過上限
   *
   * @param {boolean} force 是否忽略重試間隔（退出時使用）
   */
  function retryReleases(force) {
    const now = Date.now()
    let active = 0 // 本輪掃描時正在進行的釋放嘗試
    pendingReleases.forEach((item) => {
      if (item.attempt) {
        active++
      }
    })
    pendingReleases.forEach((item) => {
      if (active < RELEASE_CONCURRENCY && !item.attempt && (force || item.nextAt <= now)) {
        active++
        void attemptRelease(item)
      }
    })
  }

  /**
   * 跟蹤資源建立：結果返回時若歸屬已失效（會話關閉、遠端已更換），在移出建立列表前轉入待釋放，配額不出現空檔；
   * 結果未知（超時 / 網路錯誤）時轉入未知列表，繼續佔用配額與使用者維度，不再盲目重建
   *
   * @param {{ kind: 'ingress' | 'egress', ownerKey: string, isCurrent: () => boolean }} item 建立項
   * @param {Promise<Record<string, any>>} promise LiveKit 建立呼叫
   * @returns {Promise<Record<string, any>>} 建立結果
   */
  function trackCreate(item, promise) {
    inflightCreates.add(item)
    const task = promise.then((result) => {
      const id = item.kind === 'ingress' ? result.ingressId : result.egressId
      if (id && !item.isCurrent()) {
        void releaseResource({ kind: item.kind, id, ownerKey: item.ownerKey })
      }
      inflightCreates.delete(item)
      return result
    }, (error) => {
      if (isAmbiguousCreateError(error)) {
        unknownCreates.add(item)
        logger.warn('建立結果未知，保留佔位直到閘道器重啟後啟動回收', { kind: item.kind, error: error.message })
      }
      inflightCreates.delete(item)
      throw error
    })
    item.settled = task.then(() => undefined, () => undefined)
    return task
  }

  /**
   * 建立會話：同一房間 + identity 已有任何未釋放的會話或推流資源時返回 409，不替換正在推流的會話
   * <p>
   * 替換已進房的 Ingress 會觸發 participant_left，後端會據此結束私聊通話，因此由原會話 DELETE 或租約到期後才允許新建
   *
   * @param {{ room: string, identity: string, name: string, exp: number }} claims 房間 Token 授權
   * @returns {Promise<{ session: Record<string, any>, sessionToken: string }>} 會話與會話憑證
   */
  async function createSession(claims) {
    if (shuttingDown) {
      throw new GatewayError(503, 'shutting_down', '閘道器正在退出')
    }
    if (isUserBusy(userKey(claims))) {
      throw new GatewayError(409, 'session_busy', '該使用者在本房間已有小程式通話會話或資源未釋放；請先結束已有會話，持續出現請聯絡管理員')
    }
    if (countIngress() >= config.maxSessions) {
      throw new GatewayError(429, 'session_limit', '小程式閘道器會話數已達上限')
    }
    const now = Date.now()
    const sessionToken = randomBytes(32).toString('base64url')
    const session = {
      id: randomBytes(16).toString('hex'), // 會話編號，同時作為資源名字尾
      tokenDigest: digest(sessionToken), // 會話憑證摘要
      room: claims.room, // 房間名，取自 Token
      identity: claims.identity, // 使用者 identity，取自 Token
      status: 'starting', // starting / active / closed
      closed: false, // 是否已關閉；非同步步驟完成後據此清理遲到資源
      closeReason: undefined, // 關閉原因
      releaseTask: undefined, // 資源釋放任務（首次嘗試完成即結束，未確認的資源轉入待釋放重試）
      ingressId: undefined, // 小程式推流 Ingress
      pushUrl: undefined, // 小程式推流地址（含 stream key，僅返回給建立者）
      publishing: false, // 小程式推流是否已作為參與者進房
      everPublished: false, // 是否曾經進房；之後房間消失即視為通話結束
      remotes: new Map(), // 遠端 userId -> 遠端流
      waitingUserIds: [], // 已進房但尚無可轉出軌道的遠端
      overflowUserIds: [], // 超出單會話路數上限的遠端
      capacityUserIds: [], // 因全域性 Egress 上限暫未轉出的遠端
      remoteErrors: new Map(), // 遠端 userId -> 最近一次轉出失敗原因
      unknownUserIds: new Set(), // Egress 建立結果未知的遠端；本會話內不再為其重建，避免疊加未知資源
      presentUserIds: new Set(), // 最近一次同步時仍在房間內的遠端
      retryAfter: new Map(), // 遠端 userId -> 允許重試的時間
      syncing: false, // 是否正在同步房間
      syncError: undefined, // 最近一次同步失敗原因
      syncTimer: undefined, // 同步定時器
      leaseExpiresAt: now + config.leaseTtlMs, // 租約到期時間
      expiresAt: Math.min(claims.exp * 1000, now + config.maxSessionMs), // 會話最晚結束時間
    }
    sessions.set(session.id, session)
    sessionsByUser.set(userKey(session), session)
    try {
      const ingress = await trackCreate({
        kind: 'ingress',
        ownerKey: userKey(session),
        isCurrent: () => !session.closed,
      }, liveKit.createIngress({
        room: session.room,
        identity: session.identity,
        name: claims.name,
        resourceName: `${RESOURCE_PREFIX}${session.id}`,
      }))
      if (session.closed) { // 建立期間會話已關閉：轉入待釋放（與 trackCreate 的登記冪等）
        if (ingress.ingressId) {
          void releaseResource({ kind: 'ingress', id: ingress.ingressId, ownerKey: userKey(session) })
        }
        throw new GatewayError(409, 'session_closed', '會話在建立過程中已關閉')
      }
      session.ingressId = ingress.ingressId
      if (!ingress.ingressId || !ingress.url || !ingress.streamKey) {
        throw new GatewayError(502, 'ingress_url_missing', 'LiveKit 未返回 RTMP 推流地址，請檢查 ingress.rtmp_base_url')
      }
      session.pushUrl = `${ingress.url}/${ingress.streamKey}`
      session.status = 'active'
    } catch (error) {
      await closeSession(session, 'create_failed')
      if (error instanceof GatewayError) {
        throw error
      }
      logger.warn('建立 Ingress 失敗', { room: session.room, error: error.message })
      throw new GatewayError(502, 'livekit_unavailable', '建立小程式推流失敗')
    }
    session.syncTimer = setInterval(() => void syncSession(session), config.syncIntervalMs)
    void syncSession(session)
    logger.info('會話已建立', { session: session.id, room: session.room, userId: session.identity, ingressId: session.ingressId })
    return { session, sessionToken }
  }

  /**
   * 關閉會話：立即撤銷推拉流授權與會話查詢，釋放 Ingress、Egress；重複呼叫返回同一個釋放任務
   * <p>
   * 釋放任務在首次嘗試完成後結束；未確認釋放的資源保留在待釋放列表中重試，並繼續佔用配額與使用者維度
   *
   * @param {Record<string, any>} session 會話
   * @param {string} reason 關閉原因
   * @returns {Promise<void>} 釋放任務
   */
  function closeSession(session, reason) {
    if (session.releaseTask) {
      return session.releaseTask
    }
    session.closed = true
    session.closeReason = reason
    session.status = 'closed'
    clearInterval(session.syncTimer)
    sessions.delete(session.id)
    if (sessionsByUser.get(userKey(session)) === session) {
      sessionsByUser.delete(userKey(session))
    }
    const entries = Array.from(session.remotes.values())
    session.remotes.clear()
    entries.forEach((entry) => {
      if (streams.get(entry.streamName)?.entry === entry) {
        streams.delete(entry.streamName)
      }
    })
    const resources = entries.filter(entry => entry.egressId).map(entry => ({ kind: 'egress', id: entry.egressId }))
    if (session.ingressId) {
      resources.push({ kind: 'ingress', id: session.ingressId, ownerKey: userKey(session) })
    }
    session.releaseTask = Promise.all(resources.map(releaseResource)).then((results) => {
      logger.info('會話已關閉', { session: session.id, room: session.room, reason, pendingRelease: results.filter(released => !released).length })
    })
    return session.releaseTask
  }

  /**
   * 移除單路遠端流：立即撤銷授權並釋放 Egress；啟動中的 Egress 由 trackCreate 在返回後轉入待釋放
   *
   * @param {Record<string, any>} session 會話
   * @param {Record<string, any>} entry 遠端流
   */
  function removeRemoteStream(session, entry) {
    if (session.remotes.get(entry.userId) === entry) {
      session.remotes.delete(entry.userId)
    }
    if (streams.get(entry.streamName)?.entry === entry) {
      streams.delete(entry.streamName)
    }
    if (entry.egressId) {
      void releaseResource({ kind: 'egress', id: entry.egressId })
    }
  }

  /**
   * 為遠端參與者啟動 Egress；每次啟動使用新的流名與推拉流金鑰
   *
   * @param {Record<string, any>} session 會話
   * @param {string} userId 遠端 userId
   * @param {ReturnType<typeof pickMedia>} media 媒體選擇
   * @returns {Promise<void>}
   */
  async function startRemoteStream(session, userId, media) {
    const publishSecret = randomBytes(24).toString('base64url')
    const playToken = randomBytes(24).toString('base64url')
    const entry = {
      userId, // 遠端 userId
      audioSid: media.audioSid, // 轉出的音訊軌道
      videoSid: media.videoSid, // 轉出的影片軌道
      videoSource: media.videoSource, // 影片來源（CAMERA / SCREEN_SHARE），僅用於日誌排查
      videoVisible: media.videoVisible, // 影片是否可見（攝像頭靜音時為 false）
      streamName: `${STREAM_PREFIX}${session.id.slice(0, 12)}_${userId}_${randomBytes(8).toString('hex')}`, // SRS 流名
      publishDigest: digest(publishSecret), // Egress 推流金鑰摘要
      playToken, // 小程式拉流憑證明文，僅儲存在記憶體中，用於在會話查詢中重新下發 playUrl
      playDigest: digest(playToken), // 拉流憑證摘要
      egressId: undefined, // Egress 編號
      publishing: false, // SRS 是否正在接收推流
      everPublished: false, // SRS 是否收到過推流；啟動超時只看該標記
      startedAt: Date.now(), // 啟動時間
    }
    session.remotes.set(userId, entry)
    streams.set(entry.streamName, { session, entry })
    const createItem = { // Egress 建立項；結果未知時作為佔位保留
      kind: 'egress',
      ownerKey: userKey(session),
      isCurrent: () => !session.closed && session.remotes.get(userId) === entry,
    }
    try {
      const egress = await trackCreate(createItem, liveKit.startTrackCompositeEgress({
        room: session.room,
        audioTrackId: media.audioSid,
        videoTrackId: media.videoSid,
        url: `${config.srsPublishBaseUrl}/${entry.streamName}?secret=${publishSecret}`,
        encoding: config.egressEncoding,
      }))
      if (session.closed || session.remotes.get(userId) !== entry) { // 啟動期間遠端已更換：轉入待釋放（與 trackCreate 的登記冪等）
        if (egress.egressId) {
          void releaseResource({ kind: 'egress', id: egress.egressId })
        }
        return
      }
      entry.egressId = egress.egressId
      session.remoteErrors.delete(userId)
      logger.info('遠端轉出已啟動', { session: session.id, userId, egressId: egress.egressId, audio: !!media.audioSid, video: !!media.videoSid })
    } catch (error) {
      if (unknownCreates.has(createItem)) {
        session.unknownUserIds.add(userId)
      }
      if (session.closed || session.remotes.get(userId) !== entry) {
        return
      }
      removeRemoteStream(session, entry)
      if (!session.unknownUserIds.has(userId)) { // 結果未知的遠端不再重試，狀態由 unknownUserIds 返回 failed
        session.retryAfter.set(userId, Date.now() + config.egressRetryMs)
        session.remoteErrors.set(userId, 'egress_failed')
      }
      logger.warn('遠端轉出啟動失敗', { session: session.id, userId, error: error.message })
    }
  }

  /**
   * 按房間現狀同步遠端轉出：新增、按媒體組合重建、回收已結束的 Egress
   *
   * @param {Record<string, any>} session 會話
   * @returns {Promise<void>}
   */
  async function syncSession(session) {
    if (session.closed || session.syncing) {
      return
    }
    session.syncing = true
    try {
      const participants = await liveKit.listParticipants(session.room)
      if (session.closed) {
        return
      }
      if (participants === null) {
        session.publishing = false
        if (session.everPublished) {
          void closeSession(session, 'room_gone')
        }
        return
      }
      session.publishing = participants.some(participant => participant.identity === session.identity
        && participant.kind === 'INGRESS'
        && participant.state !== 'DISCONNECTED'
        && participant.tracks.length > 0)
      session.everPublished = session.everPublished || session.publishing
      const desired = new Map() // 遠端 userId -> 媒體選擇
      const waiting = []
      const overflow = []
      participants
        .filter(participant => isBusinessParticipant(participant) && participant.identity !== session.identity)
        .sort((a, b) => a.joinedAt - b.joinedAt)
        .forEach((participant) => {
          const media = pickMedia(participant)
          if (!media.audioSid && !media.videoSid) {
            waiting.push(participant.identity)
          } else if (desired.size >= config.maxRemotesPerSession) {
            overflow.push(participant.identity)
          } else {
            desired.set(participant.identity, media)
          }
        })
      Array.from(session.remotes.values()).forEach((entry) => {
        const media = desired.get(entry.userId)
        if (!media || media.audioSid !== entry.audioSid || media.videoSid !== entry.videoSid) {
          removeRemoteStream(session, entry)
        } else {
          entry.videoVisible = media.videoVisible
        }
      })
      const now = Date.now()
      // Egress 已啟動但始終沒有推到 SRS（如編碼管線一直拿不到可輸出的媒體）：停止、冷卻後重試，如實返回 failed
      Array.from(session.remotes.values()).forEach((entry) => {
        if (entry.egressId && !entry.everPublished && now - entry.startedAt > config.egressPublishTimeoutMs) {
          removeRemoteStream(session, entry)
          session.retryAfter.set(entry.userId, now + config.egressRetryMs)
          session.remoteErrors.set(entry.userId, 'egress_no_media')
          logger.warn('遠端轉出啟動超時，未收到 SRS 推流', { session: session.id, userId: entry.userId, egressId: entry.egressId, videoSource: entry.videoSource || 'NONE', audio: !!entry.audioSid })
        }
      })
      if (Array.from(session.remotes.values()).some(entry => entry.egressId && now - entry.startedAt > EGRESS_LIST_GRACE_MS)) {
        const activeIds = new Set((await liveKit.listActiveEgress(session.room)).map(item => item.egressId))
        if (session.closed) {
          return
        }
        Array.from(session.remotes.values()).forEach((entry) => {
          if (entry.egressId && now - entry.startedAt > EGRESS_LIST_GRACE_MS && !activeIds.has(entry.egressId)) {
            removeRemoteStream(session, entry)
            session.retryAfter.set(entry.userId, now + config.egressRetryMs)
            session.remoteErrors.set(entry.userId, 'egress_ended')
          }
        })
      }
      const capacity = []
      desired.forEach((media, userId) => {
        if (session.remotes.has(userId) || session.unknownUserIds.has(userId) || (session.retryAfter.get(userId) || 0) > now) {
          return
        }
        if (shuttingDown) {
          return
        }
        if (countEgress() >= config.maxEgress) {
          capacity.push(userId)
          return
        }
        void startRemoteStream(session, userId, media)
      })
      Array.from(session.retryAfter.keys()).forEach((userId) => {
        if (!desired.has(userId)) {
          session.retryAfter.delete(userId)
          session.remoteErrors.delete(userId)
        }
      })
      session.presentUserIds = new Set([...desired.keys(), ...waiting, ...overflow])
      session.waitingUserIds = waiting
      session.overflowUserIds = overflow
      session.capacityUserIds = capacity
      session.syncError = undefined
    } catch (error) {
      session.syncError = 'livekit_unavailable'
      logger.warn('同步房間失敗', { session: session.id, room: session.room, error: error.message })
    } finally {
      session.syncing = false
    }
  }

  /** 掃描租約與 Token 過期的會話，並重試到期的資源釋放 */
  function reapSessions() {
    retryReleases(false)
    const now = Date.now()
    sessions.forEach((session) => {
      if (now > session.leaseExpiresAt) {
        void closeSession(session, 'lease_expired')
      } else if (now > session.expiresAt) {
        void closeSession(session, 'token_expired')
      }
    })
  }

  /**
   * 按會話編號與會話憑證查詢會話；任何不匹配都按不存在處理
   *
   * @param {string} sessionId 會話編號
   * @param {string | undefined} sessionToken 會話憑證
   * @returns {Record<string, any>} 會話
   */
  function authorize(sessionId, sessionToken) {
    const session = SESSION_ID_PATTERN.test(sessionId) ? sessions.get(sessionId) : undefined
    if (!session || !matches(sessionToken, session.tokenDigest)) {
      throw new GatewayError(404, 'session_not_found', '會話不存在或已結束')
    }
    return session
  }

  /**
   * 續租會話並返回小程式可見狀態
   *
   * @param {Record<string, any>} session 會話
   * @returns {Record<string, any>} 會話狀態
   */
  function touch(session) {
    session.leaseExpiresAt = Date.now() + config.leaseTtlMs
    const remotes = Array.from(session.remotes.values()).map(entry => ({
      userId: Number(entry.userId),
      state: entry.publishing ? 'ready' : 'starting',
      ready: entry.publishing,
      playUrl: entry.publishing ? `${config.srsPlayBaseUrl}/${entry.streamName}?token=${entry.playToken}` : null, // SRS 收到推流後才下發，避免播放器提前拉空流
      hasAudio: !!entry.audioSid,
      hasVideo: !!entry.videoSid,
      videoVisible: entry.videoVisible,
    }))
    const listed = new Set(session.remotes.keys()) // 已輸出的遠端，避免同一遠端重複出現
    const appendState = (userIds, state) => userIds.forEach((userId) => {
      if (!listed.has(userId)) {
        listed.add(userId)
        remotes.push({ userId: Number(userId), state, ready: false, playUrl: null, hasAudio: false, hasVideo: false, videoVisible: false })
      }
    })
    appendState(session.waitingUserIds, 'waiting')
    appendState(session.overflowUserIds, 'overflow')
    appendState(session.capacityUserIds, 'capacity')
    appendState(Array.from(session.remoteErrors.keys()), 'failed')
    appendState(Array.from(session.unknownUserIds).filter(userId => session.presentUserIds.has(userId)), 'failed')
    return {
      sessionId: session.id,
      status: session.status,
      publishing: session.publishing,
      remotes,
      error: session.syncError || null,
      leaseTtlMs: config.leaseTtlMs,
      pollIntervalMs: config.pollIntervalMs,
      expiresAt: session.expiresAt,
    }
  }

  /**
   * 查詢 SRS 回撥對應的遠端流
   *
   * @param {Record<string, any>} hook SRS 回撥體
   * @returns {{ session: Record<string, any>, entry: Record<string, any> } | undefined} 遠端流
   */
  function findStream(hook) {
    if (!hook || hook.app !== config.srsApp || typeof hook.stream !== 'string') {
      return undefined
    }
    const ref = streams.get(hook.stream)
    if (!ref || ref.session.closed || ref.session.remotes.get(ref.entry.userId) !== ref.entry) {
      return undefined
    }
    return ref
  }

  /**
   * SRS on_publish：只允許閘道器啟動的 Egress 攜帶對應金鑰推流
   *
   * @param {Record<string, any>} hook SRS 回撥體
   * @returns {boolean} 是否允許
   */
  function authorizePublish(hook) {
    const ref = findStream(hook)
    if (!ref || !matches(parseHookParam(hook.param).get('secret'), ref.entry.publishDigest)) {
      return false
    }
    ref.entry.publishing = true
    ref.entry.everPublished = true
    return true
  }

  /**
   * SRS on_unpublish：標記遠端流未就緒
   *
   * @param {Record<string, any>} hook SRS 回撥體
   */
  function handleUnpublish(hook) {
    const ref = findStream(hook)
    if (ref && matches(parseHookParam(hook.param).get('secret'), ref.entry.publishDigest)) {
      ref.entry.publishing = false
    }
  }

  /**
   * SRS on_play：只允許持有本會話拉流憑證的小程式播放對應遠端流
   *
   * @param {Record<string, any>} hook SRS 回撥體
   * @returns {boolean} 是否允許
   */
  function authorizePlay(hook) {
    const ref = findStream(hook)
    return !!ref && matches(parseHookParam(hook.param).get('token'), ref.entry.playDigest)
  }

  /**
   * 判斷 Egress 是否推往本閘道器的 SRS 流
   * <p>
   * LiveKit 會把 RTMP 地址最後一段脫敏為「{首 3 位...末 3 位}」，只有 scheme / host / port / app 可信；
   * 因此歸屬以閘道器專用 app 為準：地址需為「SRS 推流根地址 / 單段流名」，且單段為完整閘道器流名或其脫敏形式
   *
   * @param {unknown} value EgressInfo 原始 JSON
   * @returns {boolean} 是否本閘道器建立
   */
  function isGatewayEgress(value) {
    if (typeof value === 'string') {
      const prefix = `${config.srsPublishBaseUrl}/`
      if (!GATEWAY_SRS_APP_PATTERN.test(config.srsApp) || !value.startsWith(prefix)) {
        return false
      }
      const segment = value.slice(prefix.length)
      return STREAM_NAME_PATTERN.test(segment.split('?')[0]) || REDACTED_STREAM_PATTERN.test(segment)
    }
    if (value && typeof value === 'object') {
      return Object.values(value).some(isGatewayEgress)
    }
    return false
  }

  /**
   * 單例項啟動時回收上次異常退出殘留的 Ingress / Egress；任一資源釋放失敗都丟擲，由呼叫方重試
   *
   * @returns {Promise<void>}
   */
  async function cleanupOrphans() {
    const ingresses = (await liveKit.listIngress()).filter(item => item.name.startsWith(RESOURCE_PREFIX))
    const egresses = (await liveKit.listActiveEgress()).filter(item => isGatewayEgress(item.raw))
    const results = await Promise.allSettled([
      ...ingresses.map(item => liveKit.deleteIngress(item.ingressId)),
      ...egresses.map(item => liveKit.stopEgress(item.egressId)),
    ])
    const failed = results.filter(result => result.status === 'rejected').length
    if (failed > 0) {
      throw new Error(`殘留資源回收失敗 ${failed} 項`)
    }
    logger.info('殘留資源回收完成', { ingress: ingresses.length, egress: egresses.length })
  }

  /**
   * 退出：拒絕新會話，關閉全部會話，等待進行中的建立返回並確認全部資源釋放
   * <p>
   * 釋放持續失敗時不會返回，由入口的退出超時以非零狀態結束；存在結果未知的建立時丟擲錯誤，同樣以非零狀態退出，避免誤報乾淨退出
   *
   * @returns {Promise<void>}
   */
  async function shutdown() {
    shuttingDown = true
    clearInterval(reaper)
    Array.from(sessions.values()).forEach(session => void closeSession(session, 'shutdown'))
    while (inflightCreates.size > 0 || pendingReleases.size > 0) {
      if (inflightCreates.size > 0) {
        await Promise.allSettled(Array.from(inflightCreates, item => item.settled))
        continue
      }
      retryReleases(true)
      await Promise.allSettled(Array.from(pendingReleases.values(), item => item.attempt))
      if (pendingReleases.size > 0) {
        await delay(SHUTDOWN_RELEASE_RETRY_MS)
      }
    }
    if (unknownCreates.size > 0) {
      throw new Error(`存在 ${unknownCreates.size} 個結果未知的 Ingress / Egress 建立，需重啟閘道器由啟動回收清理`)
    }
  }

  return {
    createSession,
    closeSession,
    authorize,
    touch,
    authorizePublish,
    handleUnpublish,
    authorizePlay,
    cleanupOrphans,
    shutdown,
  }
}
