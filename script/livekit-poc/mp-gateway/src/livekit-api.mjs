// LiveKit Server API（Twirp JSON）最小客戶端：只呼叫閘道器需要的 Room / Ingress / Egress 介面
import { signAdminToken } from './jwt.mjs'

const PARTICIPANT_KINDS = ['STANDARD', 'INGRESS', 'EGRESS', 'SIP', 'AGENT'] // ParticipantInfo.Kind 列舉
const PARTICIPANT_STATES = ['JOINING', 'JOINED', 'ACTIVE', 'DISCONNECTED'] // ParticipantInfo.State 列舉
const TRACK_TYPES = ['AUDIO', 'VIDEO', 'DATA'] // TrackType 列舉
const TRACK_SOURCES = ['UNKNOWN', 'CAMERA', 'MICROPHONE', 'SCREEN_SHARE', 'SCREEN_SHARE_AUDIO'] // TrackSource 列舉
const TWIRP_CODE_PATTERN = /^[a-z_]{1,32}$/ // Twirp 錯誤碼格式，如 not_found；不符合時按 unknown 處理

/** LiveKit API 呼叫失敗；message 只含方法、HTTP 狀態與錯誤碼，不含上游原文、Token 或推流地址 */
export class LiveKitApiError extends Error {
  /**
   * @param {number} status HTTP 狀態碼
   * @param {string} code Twirp 錯誤碼
   * @param {string} message 錯誤說明
   */
  constructor(status, code, message) {
    super(message)
    this.status = status
    this.code = code
  }
}

/**
 * 讀取 protobuf JSON 欄位；相容 snake_case 與 lowerCamelCase 輸出
 *
 * @param {Record<string, any>} value 物件
 * @param {string} snakeName snake_case 欄位名
 * @returns {any} 欄位值
 */
function field(value, snakeName) {
  if (value[snakeName] !== undefined) {
    return value[snakeName]
  }
  return value[snakeName.replace(/_([a-z])/g, (_, char) => char.toUpperCase())]
}

/**
 * 讀取列舉名；相容名稱與數字輸出，預設值按 protobuf 語義取第 0 項
 *
 * @param {string | number | undefined} value 列舉值
 * @param {string[]} names 列舉名稱表
 * @returns {string} 列舉名
 */
function enumName(value, names) {
  if (typeof value === 'number') {
    return names[value] ?? String(value)
  }
  return value || names[0]
}

/**
 * 標準化房間參與者
 *
 * @param {Record<string, any>} participant ParticipantInfo
 * @returns {{ sid: string, identity: string, kind: string, state: string, joinedAt: number, tracks: Array<{ sid: string, type: string, source: string, muted: boolean }> }} 參與者
 */
function normalizeParticipant(participant) {
  return {
    sid: participant.sid,
    identity: participant.identity || '',
    kind: enumName(participant.kind, PARTICIPANT_KINDS),
    state: enumName(participant.state, PARTICIPANT_STATES),
    joinedAt: Number(field(participant, 'joined_at') || 0),
    tracks: (participant.tracks || []).map(track => ({
      sid: track.sid,
      type: enumName(track.type, TRACK_TYPES),
      source: enumName(track.source, TRACK_SOURCES),
      muted: track.muted === true,
    })),
  }
}

/**
 * 建立 LiveKit API 客戶端；服務地址只來自部署配置，不接受客戶端傳入
 *
 * @param {{ livekitHttpUrl: string, apiKey: string, apiSecret: string, requestTimeoutMs: number }} config 閘道器配置
 * @returns {Record<string, Function>} API 方法
 */
export function createLiveKitApi(config) {
  /**
   * 呼叫 Twirp 介面
   *
   * @param {string} service 服務名，如 RoomService
   * @param {string} method 方法名
   * @param {Record<string, any>} body 請求體
   * @param {Record<string, any>} video 管理 Token 授權
   * @returns {Promise<Record<string, any>>} 響應體
   */
  async function call(service, method, body, video) {
    let response
    let text
    try {
      response = await fetch(`${config.livekitHttpUrl}/twirp/livekit.${service}/${method}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${signAdminToken(config, video)}`,
        },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(config.requestTimeoutMs),
      })
      text = await response.text()
    } catch (error) {
      // 網路錯誤 / 超時只保留型別，不透傳底層資訊
      const code = error?.name === 'TimeoutError' ? 'timeout' : 'network_error'
      throw new LiveKitApiError(0, code, `${service}.${method} 請求失敗：${code}`)
    }
    let data = {}
    try {
      data = text ? JSON.parse(text) : {}
    } catch {
      data = {}
    }
    if (!data || typeof data !== 'object' || Array.isArray(data)) { // null、陣列、數字等非物件 JSON 視為空響應，交由狀態碼與資源編號驗證處理
      data = {}
    }
    if (!response.ok) {
      // 上游 msg 可能回顯請求中的 RTMP 地址等憑證，只保留方法、HTTP 狀態與規範化的 Twirp 錯誤碼
      const code = typeof data.code === 'string' && TWIRP_CODE_PATTERN.test(data.code) ? data.code : 'unknown'
      throw new LiveKitApiError(response.status, code, `${service}.${method} 失敗：HTTP ${response.status} ${code}`)
    }
    return data
  }

  /**
   * 判斷是否為「資源不存在 / 已結束」類錯誤，釋放資源時可忽略
   *
   * @param {unknown} error 錯誤
   * @returns {boolean} 是否可忽略
   */
  function isGone(error) {
    return error instanceof LiveKitApiError
      && (error.status === 404 || error.code === 'not_found' || error.code === 'failed_precondition')
  }

  return {
    /**
     * 查詢房間參與者
     *
     * @param {string} room 房間名
     * @returns {Promise<ReturnType<typeof normalizeParticipant>[] | null>} 參與者；房間不存在返回 null
     */
    async listParticipants(room) {
      try {
        const data = await call('RoomService', 'ListParticipants', { room }, { roomAdmin: true, room })
        return (data.participants || []).map(normalizeParticipant)
      } catch (error) {
        if (error instanceof LiveKitApiError && (error.status === 404 || error.code === 'not_found')) {
          return null
        }
        throw error
      }
    },

    /**
     * 建立 RTMP Ingress；參與者身份直接使用 Token 內的 userId，保留同 identity 互踢語義
     *
     * @param {{ room: string, identity: string, name: string, resourceName: string }} options 引數
     * @returns {Promise<{ ingressId: string, url: string, streamKey: string }>} Ingress 資訊
     */
    async createIngress(options) {
      const data = await call('Ingress', 'CreateIngress', {
        input_type: 'RTMP_INPUT',
        name: options.resourceName,
        room_name: options.room,
        participant_identity: options.identity,
        participant_name: options.name,
        enable_transcoding: true,
      }, { ingressAdmin: true })
      const ingressId = field(data, 'ingress_id')
      if (typeof ingressId !== 'string' || !ingressId) { // 可能已建立但拿不到編號，交由呼叫方按結果未知處理
        throw new LiveKitApiError(502, 'invalid_response', 'Ingress.CreateIngress 響應缺少資源編號')
      }
      return {
        ingressId,
        url: data.url || '',
        streamKey: field(data, 'stream_key') || '',
      }
    },

    /**
     * 刪除 Ingress；不存在時忽略
     *
     * @param {string} ingressId Ingress 編號
     * @returns {Promise<void>}
     */
    async deleteIngress(ingressId) {
      try {
        await call('Ingress', 'DeleteIngress', { ingress_id: ingressId }, { ingressAdmin: true })
      } catch (error) {
        if (!isGone(error)) {
          throw error
        }
      }
    },

    /**
     * 列出全部 Ingress，用於啟動時回收本閘道器殘留資源
     *
     * @returns {Promise<Array<{ ingressId: string, name: string }>>} Ingress 列表
     */
    async listIngress() {
      const data = await call('Ingress', 'ListIngress', {}, { ingressAdmin: true })
      return (data.items || []).map(item => ({ ingressId: field(item, 'ingress_id'), name: item.name || '' }))
    },

    /**
     * 啟動單個遠端參與者的 Track Composite Egress，推 RTMP 到 SRS
     *
     * @param {{ room: string, audioTrackId?: string, videoTrackId?: string, url: string, encoding: Record<string, number> }} options 引數
     * @returns {Promise<{ egressId: string }>} Egress 資訊
     */
    async startTrackCompositeEgress(options) {
      const data = await call('Egress', 'StartTrackCompositeEgress', {
        room_name: options.room,
        audio_track_id: options.audioTrackId || '',
        video_track_id: options.videoTrackId || '',
        stream_outputs: [{ protocol: 'RTMP', urls: [options.url] }],
        advanced: {
          width: options.encoding.width,
          height: options.encoding.height,
          framerate: options.encoding.framerate,
          audio_codec: 'AAC',
          audio_bitrate: options.encoding.audioBitrate,
          video_codec: 'H264_BASELINE',
          video_bitrate: options.encoding.videoBitrate,
          key_frame_interval: options.encoding.keyFrameInterval,
        },
      }, { roomRecord: true })
      const egressId = field(data, 'egress_id')
      if (typeof egressId !== 'string' || !egressId) { // 可能已建立但拿不到編號，交由呼叫方按結果未知處理
        throw new LiveKitApiError(502, 'invalid_response', 'Egress.StartTrackCompositeEgress 響應缺少資源編號')
      }
      return { egressId }
    },

    /**
     * 停止 Egress；已結束或不存在時忽略
     *
     * @param {string} egressId Egress 編號
     * @returns {Promise<void>}
     */
    async stopEgress(egressId) {
      try {
        await call('Egress', 'StopEgress', { egress_id: egressId }, { roomRecord: true })
      } catch (error) {
        if (!isGone(error)) {
          throw error
        }
      }
    },

    /**
     * 列出活躍 Egress
     *
     * @param {string | undefined} room 房間名；為空時列出全部
     * @returns {Promise<Array<{ egressId: string, raw: Record<string, any> }>>} 活躍 Egress
     */
    async listActiveEgress(room) {
      const data = await call('Egress', 'ListEgress', room ? { room_name: room, active: true } : { active: true }, { roomRecord: true })
      return (data.items || []).map(item => ({ egressId: field(item, 'egress_id'), raw: item }))
    },
  }
}
