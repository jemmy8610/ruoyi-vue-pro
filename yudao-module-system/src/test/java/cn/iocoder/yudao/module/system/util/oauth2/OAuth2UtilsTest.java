package cn.iocoder.yudao.module.system.util.oauth2;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link OAuth2Utils} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class OAuth2UtilsTest {

    @Test
    public void testBuildAuthorizationCodeRedirectUri() {
        // 準備引數
        String redirectUri = "https://www.iocoder.cn/callback";
        String authorizationCode = "test_code";
        String state = "test_state";

        // 呼叫
        String result = OAuth2Utils.buildAuthorizationCodeRedirectUri(redirectUri, authorizationCode, state);
        // 斷言
        assertEquals("https://www.iocoder.cn/callback?code=test_code&state=test_state", result);
    }

    @Test
    public void testBuildAuthorizationCodeRedirectUri_stateNull() {
        // 準備引數
        String redirectUri = "https://www.iocoder.cn/callback?from=yudao";

        // 呼叫
        String result = OAuth2Utils.buildAuthorizationCodeRedirectUri(redirectUri, "test_code", null);
        // 斷言：保留原有引數，且不拼接 state
        assertEquals("https://www.iocoder.cn/callback?from=yudao&code=test_code", result);
    }

    @Test
    public void testBuildImplicitRedirectUri() {
        // 準備引數
        String redirectUri = "https://www.iocoder.cn/callback";
        List<String> scopes = Arrays.asList("user.read", "user.write");
        Map<String, Object> additionalInformation = new HashMap<>();
        additionalInformation.put("tenant", "yudao");
        additionalInformation.put("ignored", null);

        // 呼叫
        String result = OAuth2Utils.buildImplicitRedirectUri(redirectUri, "test_token", "test_state",
                null, scopes, additionalInformation);
        // 斷言：權杖放在 fragment 中，附加資訊去掉 extra_ 字首，值為 null 的附加資訊不拼接
        assertEquals("https://www.iocoder.cn/callback#access_token=test_token&token_type=bearer"
                + "&state=test_state&scope=user.read%20user.write&tenant=yudao", result);
    }

    @Test
    public void testBuildImplicitRedirectUri_expiresIn() {
        // 準備引數
        LocalDateTime expireTime = LocalDateTime.now().plusSeconds(3600);

        // 呼叫
        String result = OAuth2Utils.buildImplicitRedirectUri("https://www.iocoder.cn/callback", "test_token",
                null, expireTime, Collections.<String>emptyList(), Collections.<String, Object>emptyMap());
        // 斷言：沒有 state、scope 時不拼接，expires_in 為剩餘秒數
        String prefix = "https://www.iocoder.cn/callback#access_token=test_token&token_type=bearer&expires_in=";
        assertTrue(result.startsWith(prefix), result);
        long expiresIn = Long.parseLong(result.substring(prefix.length()));
        assertTrue(expiresIn > 3590 && expiresIn <= 3600, String.valueOf(expiresIn));
    }

    @Test
    public void testBuildUnsuccessfulRedirect_code() {
        // 呼叫
        String result = OAuth2Utils.buildUnsuccessfulRedirect("https://www.iocoder.cn/callback", "code",
                "test_state", "access_denied", "User denied access");
        // 斷言：授權碼模式，錯誤資訊拼接在 query 中
        assertEquals("https://www.iocoder.cn/callback?error=access_denied"
                + "&error_description=User%20denied%20access&state=test_state", result);
    }

    @Test
    public void testBuildUnsuccessfulRedirect_token() {
        // 呼叫
        String result = OAuth2Utils.buildUnsuccessfulRedirect("https://www.iocoder.cn/callback", "token",
                null, "access_denied", "User denied access");
        // 斷言：簡化模式，錯誤資訊拼接在 fragment 中
        assertEquals("https://www.iocoder.cn/callback#error=access_denied"
                + "&error_description=User%20denied%20access", result);
    }

    @Test
    public void testBuildScopes() {
        // 呼叫
        List<String> scopes = OAuth2Utils.buildScopes("user.read user.write");
        String scopeStr = OAuth2Utils.buildScopeStr(scopes);
        // 斷言
        assertEquals(Arrays.asList("user.read", "user.write"), scopes);
        assertEquals("user.read user.write", scopeStr);
    }

}
