package cn.iocoder.yudao.framework.sse.core.controller;

import cn.iocoder.yudao.framework.sse.core.session.SseCloseReasonEnum;
import cn.iocoder.yudao.framework.sse.core.session.SseConnection;
import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import cn.iocoder.yudao.framework.sse.core.codec.SseEventEncoder;
import cn.iocoder.yudao.framework.sse.core.codec.SseResponseHeaderSupport;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.sse.config.SseProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/**
 * SSE 連線的 Controller
 *
 * 1. 路徑與 WebSocket 的 /infra/ws 一樣不帶 /admin-api、/app-api 字首，管理端和使用者端共用；需要登入，由 TokenAuthenticationFilter 認證，
 *    token 優先從 Authorization 請求頭讀取，相容 ?token= 引數（原生 EventSource 無法設定請求頭）
 * 2. userType、tenantId 只取自 LoginUser，忽略請求引數和 tenant-id 請求頭，防止跨租戶訂閱
 * 3. 只在 yudao.sse.enable=true 時註冊
 *
 * @author 芋道原始碼
 */
@RestController
@RequestMapping("${yudao.sse.path:/infra/sse}")
@RequiredArgsConstructor
@Slf4j
public class SseController {

    private static final String HEADER_LAST_EVENT_ID = "Last-Event-ID";
    /**
     * 客戶端編號的格式：1-64 位字母、數字、下劃線、中劃線
     */
    private static final String CLIENT_ID_REGEX = "^[A-Za-z0-9_-]{1,64}$";

    private final SseEmitterSessionManager sessionManager;

    private final SseProperties sseProperties;

    /**
     * 建立 SSE 連線
     *
     * @param clientId 客戶端編號，由前端為每個頁籤生成；同一客戶端重連時替換舊連線
     * @param lastEventId 瀏覽器重連時攜帶的最後事件編號，v1 只記錄日誌，不補發
     */
    @GetMapping("/connect")
    public ResponseEntity<SseEmitter> connect(@RequestParam(value = "clientId", required = false) String clientId,
                                              @RequestHeader(value = HEADER_LAST_EVENT_ID, required = false) String lastEventId,
                                              HttpServletRequest request) {
        // 1. 驗證登入使用者
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null || loginUser.getUserType() == null || loginUser.getId() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (StrUtil.isNotEmpty(clientId) && !clientId.matches(CLIENT_ID_REGEX)) {
            return ResponseEntity.badRequest().build();
        }

        // 2.1 建立連線
        SseEmitter emitter = new SseEmitter(sseProperties.getEmitterTimeout().toMillis());
        SseConnection connection = new SseConnection(emitter, loginUser.getTenantId(), loginUser.getUserType(),
                loginUser.getId(), StrUtil.emptyToNull(clientId), loginUser.getExpiresTime());
        // 2.2 生命週期回撥：完成、超時、異常，統一標記關閉並冪等移除
        String connectionId = connection.getConnectionId();
        emitter.onCompletion(() -> {
            connection.markClosed();
            sessionManager.remove(connection);
        });
        emitter.onTimeout(() -> {
            log.debug("[connect][連線({}) 超時，等待客戶端重連]", connectionId);
            sessionManager.abort(connection, null);
        });
        emitter.onError(ex -> {
            log.debug("[connect][連線({}) 異常]", connectionId, ex);
            connection.markClosed();
            sessionManager.remove(connection);
        });
        // 2.3 先傳送連線成功事件：響應返回前的傳送會先快取，保證 connected 是第一幀，早於註冊後投遞的業務事件
        SseConnection.SendResult result = connection.send(SseEventEncoder.encodeConnected(connectionId,
                        sseProperties.getHeartbeatInterval().toMillis(), sseProperties.getRetryInterval().toMillis()),
                sseProperties.getSendTimeout().toMillis());
        if (result != SseConnection.SendResult.SUCCESS) {
            connection.markClosed();
            emitter.complete();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }

        // 3. 註冊連線：已停機時返回 503
        if (!sessionManager.register(connection)) {
            log.warn("[connect][使用者({}) 連線被拒絕，服務停機中，請求({})]",
                    connection.getUserKey(), maskToken(request));
            connection.markClosed();
            emitter.complete();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        log.info("[connect][連線({}) 使用者({}) 客戶端({}) 已建立，Last-Event-ID({})]",
                connectionId, connection.getUserKey(), connection.getClientId(), lastEventId);
        return ResponseEntity.ok().headers(SseResponseHeaderSupport.buildHeaders(request)).body(emitter);
    }

    /**
     * 主動關閉 SSE 連線
     *
     * 只能關閉目前登入使用者自己的連線。叢集部署時，請求可能落到其它節點，此時返回 false，前端仍需在本地中止連線
     *
     * @param connectionId 連線編號
     */
    @PostMapping("/close")
    public CommonResult<Boolean> close(@RequestParam("connectionId") String connectionId) {
        // 1. 驗證登入使用者
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            return CommonResult.error(GlobalErrorCodeConstants.UNAUTHORIZED);
        }
        // 2.1 連線不在本節點：返回 false，由前端自行中止
        SseConnection connection = sessionManager.getConnection(connectionId);
        if (connection == null) {
            return success(false);
        }
        // 2.2 只能關閉自己的連線
        if (ObjUtil.notEqual(connection.getTenantId(), loginUser.getTenantId())
                || ObjUtil.notEqual(connection.getUserType(), loginUser.getUserType())
                || ObjUtil.notEqual(connection.getUserId(), loginUser.getId())) {
            log.warn("[close][使用者({}/{}/{}) 嘗試關閉他人的連線({})]", loginUser.getTenantId(),
                    loginUser.getUserType(), loginUser.getId(), connectionId);
            return CommonResult.error(GlobalErrorCodeConstants.FORBIDDEN);
        }

        // 3. 關閉連線
        sessionManager.close(connection, SseCloseReasonEnum.CLIENT_CLOSE);
        return success(true);
    }

    /**
     * 脫敏請求地址中的 token 引數，避免權杖進入日誌
     *
     * @param request 請求
     * @return 脫敏後的請求地址
     */
    static String maskToken(HttpServletRequest request) {
        String query = request.getQueryString();
        if (StrUtil.isEmpty(query)) {
            return request.getRequestURI();
        }
        return request.getRequestURI() + "?" + maskTokenQuery(query);
    }

    static String maskTokenQuery(String query) {
        return query.replaceAll("(?i)(^|&)(token|access_token)=[^&]*", "$1$2=***");
    }

}
