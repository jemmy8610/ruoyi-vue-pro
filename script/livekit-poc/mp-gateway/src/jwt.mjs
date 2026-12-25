// LiveKit 房間 Token 驗證與閘道器管理 Token 簽發：僅支援 HS256，與後端 LiveKitClient.signJoinToken 保持一致
import { createHmac, timingSafeEqual } from 'node:crypto'

const MAX_TOKEN_LENGTH = 4096 // 拒絕超長 Token，避免無意義的解析開銷
const USER_IDENTITY_PATTERN = /^[1-9]\d{0,18}$/ // 業務 identity：數字 userId，與後端 buildIdentity 一致
const MAX_ROOM_LENGTH = 128 // 房間名長度上限

/** 房間 Token 驗證失敗；status 為返回給客戶端的 HTTP 狀態碼 */
export class TokenError extends Error {
  /**
   * @param {string} code 錯誤碼
   * @param {string} message 錯誤說明（不包含 Token 內容）
   * @param {number} status HTTP 狀態碼
   */
  constructor(code, message, status = 401) {
    super(message)
    this.code = code
    this.status = status
  }
}

/**
 * 解碼 JWT 的 JSON 段
 *
 * @param {string} segment base64url 段
 * @returns {Record<string, any>} JSON 物件
 */
function decodeSegment(segment) {
  try {
    const value = JSON.parse(Buffer.from(segment, 'base64url').toString('utf8'))
    if (value && typeof value === 'object' && !Array.isArray(value)) {
      return value
    }
  } catch {
    // 統一按格式錯誤處理
  }
  throw new TokenError('invalid_token', 'Token 格式錯誤')
}

/**
 * 計算 HS256 簽名
 *
 * @param {string} signingInput header.payload
 * @param {string} secret 簽名金鑰
 * @returns {Buffer} 簽名位元組
 */
function sign(signingInput, secret) {
  return createHmac('sha256', secret).update(signingInput).digest()
}

/**
 * 驗證後端簽發的 LiveKit 房間 Token，並以 Token 內的房間與身份為準
 *
 * @param {string | undefined} token 房間 Token
 * @param {{ apiKey: string, apiSecret: string, clockSkewSec: number }} config 閘道器配置
 * @param {number} nowSec 目前時間（秒），便於測試
 * @returns {{ room: string, identity: string, name: string, exp: number }} 授權資訊
 */
export function verifyRoomToken(token, config, nowSec = Math.floor(Date.now() / 1000)) {
  if (typeof token !== 'string' || !token || token.length > MAX_TOKEN_LENGTH) {
    throw new TokenError('missing_token', '缺少房間 Token')
  }
  const parts = token.split('.')
  if (parts.length !== 3 || parts.some(part => !/^[\w-]+$/.test(part))) {
    throw new TokenError('invalid_token', 'Token 格式錯誤')
  }
  const header = decodeSegment(parts[0])
  if (header.alg !== 'HS256' || (header.typ !== undefined && header.typ !== 'JWT')) {
    throw new TokenError('invalid_token', '僅支援 HS256 Token')
  }
  const expected = sign(`${parts[0]}.${parts[1]}`, config.apiSecret)
  const actual = Buffer.from(parts[2], 'base64url')
  if (actual.length !== expected.length || !timingSafeEqual(actual, expected)) {
    throw new TokenError('invalid_signature', 'Token 簽名無效')
  }
  const payload = decodeSegment(parts[1])
  if (payload.iss !== config.apiKey) {
    throw new TokenError('invalid_issuer', 'Token 簽發方不匹配')
  }
  if (typeof payload.exp !== 'number' || payload.exp + config.clockSkewSec <= nowSec) {
    throw new TokenError('token_expired', 'Token 已過期')
  }
  if (typeof payload.nbf !== 'number' || payload.nbf - config.clockSkewSec > nowSec) {
    throw new TokenError('token_not_active', 'Token 尚未生效')
  }
  if (typeof payload.sub !== 'string' || !USER_IDENTITY_PATTERN.test(payload.sub)) {
    throw new TokenError('invalid_identity', 'Token 身份不是業務使用者', 403)
  }
  const video = payload.video
  if (!video || typeof video !== 'object'
    || video.roomJoin !== true
    || typeof video.room !== 'string' || !video.room || video.room.length > MAX_ROOM_LENGTH
    || video.canPublish !== true || video.canSubscribe !== true
    || video.hidden === true || video.recorder === true) {
    throw new TokenError('insufficient_grant', 'Token 缺少進房、釋出或訂閱授權', 403)
  }
  if (Array.isArray(video.canPublishSources)
    && !(video.canPublishSources.includes('camera') && video.canPublishSources.includes('microphone'))) {
    throw new TokenError('insufficient_grant', 'Token 不允許釋出攝像頭和麥克風', 403)
  }
  return {
    room: video.room,
    identity: payload.sub,
    name: typeof payload.name === 'string' && payload.name ? payload.name.slice(0, 128) : payload.sub,
    exp: payload.exp,
  }
}

/**
 * 簽發呼叫 LiveKit Server API 的短期管理 Token
 *
 * @param {{ apiKey: string, apiSecret: string }} config 閘道器配置
 * @param {Record<string, any>} video 授權，如 { roomAdmin: true, room }
 * @param {number} ttlSec 有效期（秒）
 * @returns {string} JWT
 */
export function signAdminToken(config, video, ttlSec = 300) {
  const nowSec = Math.floor(Date.now() / 1000)
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url')
  const payload = Buffer.from(JSON.stringify({
    iss: config.apiKey,
    sub: 'yudao-mp-gateway',
    nbf: nowSec - 5,
    exp: nowSec + ttlSec,
    video,
  })).toString('base64url')
  return `${header}.${payload}.${sign(`${header}.${payload}`, config.apiSecret).toString('base64url')}`
}
