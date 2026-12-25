package cn.iocoder.yudao.framework.websocket.core.util;

import cn.iocoder.yudao.framework.security.core.LoginUser;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;

/**
 * 專屬於 web 包的工具類
 *
 * @author 芋道原始碼
 */
public class WebSocketFrameworkUtils {

    public static final String ATTRIBUTE_LOGIN_USER = "LOGIN_USER";
    public static final String ATTRIBUTE_CLIENT_ID = "CLIENT_ID";

    /**
     * 客戶端編號的請求引數
     */
    public static final String PARAMETER_CLIENT_ID = "clientId";

    /**
     * 設定目前使用者
     *
     * @param loginUser 登入使用者
     * @param attributes Session
     */
    public static void setLoginUser(LoginUser loginUser, Map<String, Object> attributes) {
        attributes.put(ATTRIBUTE_LOGIN_USER, loginUser);
    }

    /**
     * 取得目前使用者
     *
     * @return 目前使用者
     */
    public static LoginUser getLoginUser(WebSocketSession session) {
        return (LoginUser) session.getAttributes().get(ATTRIBUTE_LOGIN_USER);
    }

    /**
     * 獲得目前使用者的編號
     *
     * @return 使用者編號
     */
    public static Long getLoginUserId(WebSocketSession session) {
        LoginUser loginUser = getLoginUser(session);
        return loginUser != null ? loginUser.getId() : null;
    }

    /**
     * 獲得目前使用者的型別
     *
     * @return 使用者編號
     */
    public static Integer getLoginUserType(WebSocketSession session) {
        LoginUser loginUser = getLoginUser(session);
        return loginUser != null ? loginUser.getUserType() : null;
    }

    /**
     * 獲得目前使用者的租戶編號
     *
     * @param session Session
     * @return 租戶編號
     */
    public static Long getTenantId(WebSocketSession session) {
        LoginUser loginUser = getLoginUser(session);
        return loginUser != null ? loginUser.getTenantId() : null;
    }

    /**
     * 設定客戶端編號
     *
     * @param clientId 客戶端編號
     * @param attributes Session
     */
    public static void setClientId(String clientId, Map<String, Object> attributes) {
        if (clientId != null) {
            attributes.put(ATTRIBUTE_CLIENT_ID, clientId);
        }
    }

    /**
     * 獲得客戶端編號
     *
     * @param session Session
     * @return 客戶端編號
     */
    public static String getClientId(WebSocketSession session) {
        return (String) session.getAttributes().get(ATTRIBUTE_CLIENT_ID);
    }

    /**
     * 判斷客戶端編號是否合法：1-64 位字母、數字、下劃線、中劃線
     *
     * @param clientId 客戶端編號
     * @return 是否合法
     */
    public static boolean isValidClientId(String clientId) {
        return clientId != null && clientId.matches("^[A-Za-z0-9_-]{1,64}$");
    }

}
