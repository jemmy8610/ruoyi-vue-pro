package cn.iocoder.yudao.framework.websocket.core.security;

import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.filter.TokenAuthenticationFilter;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.websocket.core.util.WebSocketFrameworkUtils;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * 登入使用者的 {@link HandshakeInterceptor} 實現類
 *
 * 流程如下：
 * 1. 前端連線 websocket 時，會透過拼接 ?token={token} 到 ws:// 連線後，這樣它可以被 {@link TokenAuthenticationFilter} 所認證透過
 * 2. {@link LoginUserHandshakeInterceptor} 負責把 {@link LoginUser} 新增到 {@link WebSocketSession} 中
 * 3. 可選拼接 &clientId={clientId}，同一客戶端重連時替換舊連線
 *
 * @author 芋道原始碼
 */
public class LoginUserHandshakeInterceptor implements HandshakeInterceptor {

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            return false;
        }
        WebSocketFrameworkUtils.setLoginUser(loginUser, attributes);
        WebSocketFrameworkUtils.setClientId(getClientId(request), attributes);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // do nothing
    }

    /**
     * 從握手請求的引數中，獲得客戶端編號
     *
     * 只支援 Servlet 請求。引數缺失或格式不合法時返回 null，此時連線不參與同客戶端的舊連線替換。
     *
     * @param request 握手請求
     * @return 客戶端編號
     */
    private static String getClientId(ServerHttpRequest request) {
        if (!(request instanceof ServletServerHttpRequest)) {
            return null;
        }
        String clientId = ((ServletServerHttpRequest) request).getServletRequest().getParameter(WebSocketFrameworkUtils.PARAMETER_CLIENT_ID);
        return WebSocketFrameworkUtils.isValidClientId(clientId) ? clientId : null;
    }

}
