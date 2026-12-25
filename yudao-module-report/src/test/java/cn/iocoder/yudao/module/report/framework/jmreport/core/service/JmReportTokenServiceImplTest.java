package cn.iocoder.yudao.module.report.framework.jmreport.core.service;

import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCheckRespDTO;
import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.security.config.SecurityProperties;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.UNAUTHORIZED;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link JmReportTokenServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class JmReportTokenServiceImplTest extends BaseMockitoUnitTest {

    @InjectMocks
    private JmReportTokenServiceImpl jmReportTokenService;

    @Mock
    private OAuth2TokenCommonApi oauth2TokenApi;
    @Mock
    private PermissionCommonApi permissionApi;
    @Mock
    private SecurityProperties securityProperties;

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void testGetPermissions_superAdmin() {
        // 準備引數
        Long userId = randomLongId();
        Long tenantId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(tenantId),
                new MockHttpServletRequest());
        // mock 方法
        when(permissionApi.hasAnyRoles(userId, RoleCodeEnum.SUPER_ADMIN.getCode())).thenReturn(true);

        // 呼叫
        String[] permissions = jmReportTokenService.getPermissions("token");
        // 斷言：原有的大屏許可權仍保留
        assertTrue(ArrayUtil.containsAll(permissions, "drag:datasource:testConnection", "drag:analysis:sql",
                "onl:drag:page:delete"));
        // 斷言：大屏只驗證許可權、未配置時超級管理員會被拒絕的三處
        assertTrue(ArrayUtil.containsAll(permissions, "drag:datasource:queryById", "drag:datasource:deleteBatch",
                "onl:drag:getRawTableData"));
        // 斷言：報表設計器的擴充套件許可權
        assertTrue(ArrayUtil.containsAll(permissions, "jmreport:datasource:query", "jmreport:exportJob:export",
                "jmreport:ai:tableMeta"));
        assertEquals(permissions.length, ArrayUtil.distinct(permissions).length);
        assertEquals(tenantId, TenantContextHolder.getTenantId());
    }

    @Test
    public void testGetPermissions_notSuperAdmin() {
        // 準備引數
        Long userId = randomLongId();
        Long tenantId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(tenantId),
                new MockHttpServletRequest());
        // mock 方法
        when(permissionApi.hasAnyRoles(userId, RoleCodeEnum.SUPER_ADMIN.getCode())).thenReturn(false);

        // 呼叫
        String[] permissions = jmReportTokenService.getPermissions("token");
        // 斷言
        assertNull(permissions);
        assertEquals(tenantId, TenantContextHolder.getTenantId());
    }

    @Test
    public void testGetPermissions_returnCopy() {
        // 準備引數
        Long userId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(randomLongId()),
                new MockHttpServletRequest());
        // mock 方法
        when(permissionApi.hasAnyRoles(userId, RoleCodeEnum.SUPER_ADMIN.getCode())).thenReturn(true);

        // 呼叫：修改第一次返回的陣列
        String[] permissions = jmReportTokenService.getPermissions("token");
        String first = permissions[0];
        permissions[0] = randomString();
        // 斷言：不影響下一次返回的許可權
        String[] permissions2 = jmReportTokenService.getPermissions("token");
        assertNotSame(permissions, permissions2);
        assertEquals(first, permissions2[0]);
    }

    @Test
    public void testGetPermissions_notLogin() {
        // 呼叫
        String[] permissions = jmReportTokenService.getPermissions("token");
        // 斷言
        assertNull(permissions);
        assertNull(TenantContextHolder.getTenantId());
        verifyNoInteractions(permissionApi);
    }

    @Test
    public void testGetRoles_superAdmin() {
        // 準備引數
        Long userId = randomLongId();
        Long tenantId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(tenantId),
                new MockHttpServletRequest());
        // mock 方法
        when(permissionApi.hasAnyRoles(userId, RoleCodeEnum.SUPER_ADMIN.getCode())).thenReturn(true);

        // 呼叫
        String[] roles = jmReportTokenService.getRoles("token");
        // 斷言
        assertArrayEquals(new String[]{"admin"}, roles);
        assertEquals(tenantId, TenantContextHolder.getTenantId());
    }

    @Test
    public void testGetRoles_notSuperAdmin() {
        // 準備引數
        Long userId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(randomLongId()),
                new MockHttpServletRequest());
        // mock 方法
        when(permissionApi.hasAnyRoles(userId, RoleCodeEnum.SUPER_ADMIN.getCode())).thenReturn(false);

        // 呼叫
        String[] roles = jmReportTokenService.getRoles("token");
        // 斷言
        assertNull(roles);
    }

    @Test
    public void testGetRoles_notLogin() {
        // 呼叫
        String[] roles = jmReportTokenService.getRoles("token");
        // 斷言
        assertNull(roles);
        verifyNoInteractions(permissionApi);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Authorization", "X-Custom-Authorization"})
    public void testCustomApiHeader_success(String tokenHeader) {
        // 準備引數
        String token = randomString();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Access-Token", token);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        // mock 方法
        when(securityProperties.getTokenHeader()).thenReturn(tokenHeader);

        // 呼叫
        HttpHeaders headers = jmReportTokenService.customApiHeader();
        // 斷言：按配置的 Header 名，以 Bearer 格式轉發 X-Access-Token
        assertEquals(1, headers.size());
        assertEquals(Collections.singletonList("Bearer " + token), headers.get(tokenHeader));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    public void testCustomApiHeader_tokenBlank(String token) {
        // 準備引數：token 為 null 時，不傳遞 X-Access-Token
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (token != null) {
            request.addHeader("X-Access-Token", token);
        }
        // 其它位置的 token 不讀取
        request.addHeader("Authorization", "Bearer " + randomString());
        request.setParameter("token", randomString());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        // mock 方法：提供預設的有效配置，用於確認不會因為配置讀取而輸出 Header
        lenient().when(securityProperties.getTokenHeader()).thenReturn(new SecurityProperties().getTokenHeader());

        // 呼叫
        HttpHeaders headers = jmReportTokenService.customApiHeader();
        // 斷言
        assertTrue(headers.isEmpty());
        verifyNoInteractions(securityProperties);
    }

    @Test
    public void testCustomApiHeader_noRequest() {
        // 呼叫：無請求上下文，例如說非 Web 執行緒
        HttpHeaders headers = jmReportTokenService.customApiHeader();
        // 斷言
        assertTrue(headers.isEmpty());
        verifyNoInteractions(securityProperties);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testVerifyToken_success(boolean oldIgnore) {
        // 準備引數
        String token = randomString();
        TenantContextHolder.setIgnore(oldIgnore);
        // 設定登入使用者時，會從請求中讀取認證細節
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        OAuth2AccessTokenCheckRespDTO accessToken = new OAuth2AccessTokenCheckRespDTO().setUserId(randomLongId())
                .setUserType(UserTypeEnum.ADMIN.getValue()).setTenantId(randomLongId())
                .setScopes(Collections.singletonList("user.read"));
        // mock 方法：記錄查詢 token 時，是否忽略租戶
        AtomicBoolean ignoreOnCheck = new AtomicBoolean();
        when(oauth2TokenApi.checkAccessToken(token)).thenAnswer(invocation -> {
            ignoreOnCheck.set(TenantContextHolder.isIgnore());
            return accessToken;
        });

        // 呼叫
        Boolean result = jmReportTokenService.verifyToken(token);
        // 斷言：認證透過，查詢 token 時忽略租戶
        assertTrue(result);
        assertTrue(ignoreOnCheck.get());
        // 斷言：設定登入使用者
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        assertNotNull(loginUser);
        assertEquals(accessToken.getUserId(), loginUser.getId());
        assertEquals(accessToken.getUserType(), loginUser.getUserType());
        assertEquals(accessToken.getTenantId(), loginUser.getTenantId());
        assertEquals(accessToken.getScopes(), loginUser.getScopes());
        // 斷言：不再忽略租戶，並使用登入使用者的租戶
        assertFalse(TenantContextHolder.isIgnore());
        assertEquals(accessToken.getTenantId(), TenantContextHolder.getTenantId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testVerifyToken_tokenNotExists(boolean oldIgnore) {
        // 準備引數
        String token = randomString();
        TenantContextHolder.setIgnore(oldIgnore);
        // mock 方法：token 不存在時，返回 null
        AtomicBoolean ignoreOnCheck = new AtomicBoolean();
        when(oauth2TokenApi.checkAccessToken(token)).thenAnswer(invocation -> {
            ignoreOnCheck.set(TenantContextHolder.isIgnore());
            return null;
        });

        // 呼叫
        Boolean result = jmReportTokenService.verifyToken(token);
        // 斷言：認證失敗，恢復進入前的忽略租戶狀態
        assertFalse(result);
        assertTrue(ignoreOnCheck.get());
        assertEquals(oldIgnore, TenantContextHolder.isIgnore());
        assertNull(TenantContextHolder.getTenantId());
        assertNull(SecurityFrameworkUtils.getLoginUser());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testVerifyToken_tokenInvalid(boolean oldIgnore) {
        // 準備引數
        String token = randomString();
        TenantContextHolder.setIgnore(oldIgnore);
        // mock 方法：token 無效、過期時，丟擲 ServiceException
        AtomicBoolean ignoreOnCheck = new AtomicBoolean();
        when(oauth2TokenApi.checkAccessToken(token)).thenAnswer(invocation -> {
            ignoreOnCheck.set(TenantContextHolder.isIgnore());
            throw new ServiceException(UNAUTHORIZED);
        });

        // 呼叫
        Boolean result = jmReportTokenService.verifyToken(token);
        // 斷言：認證失敗，恢復進入前的忽略租戶狀態
        assertFalse(result);
        assertTrue(ignoreOnCheck.get());
        assertEquals(oldIgnore, TenantContextHolder.isIgnore());
        assertNull(TenantContextHolder.getTenantId());
        assertNull(SecurityFrameworkUtils.getLoginUser());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testVerifyToken_unexpectedException(boolean oldIgnore) {
        // 準備引數
        String token = randomString();
        TenantContextHolder.setIgnore(oldIgnore);
        // mock 方法：查詢 token 時，丟擲非認證失敗的異常
        IllegalStateException exception = new IllegalStateException(randomString());
        AtomicBoolean ignoreOnCheck = new AtomicBoolean();
        when(oauth2TokenApi.checkAccessToken(token)).thenAnswer(invocation -> {
            ignoreOnCheck.set(TenantContextHolder.isIgnore());
            throw exception;
        });

        // 呼叫，並斷言：原異常照常丟擲，不被包裝
        IllegalStateException actual = assertThrows(IllegalStateException.class,
                () -> jmReportTokenService.verifyToken(token));
        assertSame(exception, actual);
        // 斷言：恢復進入前的忽略租戶狀態
        assertTrue(ignoreOnCheck.get());
        assertEquals(oldIgnore, TenantContextHolder.isIgnore());
        assertNull(TenantContextHolder.getTenantId());
        assertNull(SecurityFrameworkUtils.getLoginUser());
    }

    @Test
    public void testVerifyToken_loggedIn() {
        // 準備引數：已登入，例如說請求已經過 TokenAuthenticationFilter 認證
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(randomLongId()).setTenantId(randomLongId()),
                new MockHttpServletRequest());

        // 呼叫
        Boolean result = jmReportTokenService.verifyToken(randomString());
        // 斷言：直接透過，不再查詢 token
        assertTrue(result);
        verifyNoInteractions(oauth2TokenApi);
    }

    @ParameterizedTest
    @NullAndEmptySource
    public void testVerifyToken_tokenEmpty(String token) {
        // 呼叫
        Boolean result = jmReportTokenService.verifyToken(token);
        // 斷言：認證失敗，不查詢 token，也不修改租戶上下文
        assertFalse(result);
        verifyNoInteractions(oauth2TokenApi);
        assertFalse(TenantContextHolder.isIgnore());
        assertNull(SecurityFrameworkUtils.getLoginUser());
    }

    @Test
    public void testGetUsername_loggedIn() {
        // 準備引數：已登入
        Long userId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(userId).setTenantId(randomLongId()),
                new MockHttpServletRequest());

        // 呼叫
        String username = jmReportTokenService.getUsername(randomString());
        // 斷言：返回登入使用者的編號，不再查詢 token
        assertEquals(String.valueOf(userId), username);
        verifyNoInteractions(oauth2TokenApi);
    }

    @Test
    public void testGetUsername_byToken() {
        // 準備引數：未登入
        String token = randomString();
        // 設定登入使用者時，會從請求中讀取認證細節
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        OAuth2AccessTokenCheckRespDTO accessToken = new OAuth2AccessTokenCheckRespDTO().setUserId(randomLongId())
                .setUserType(UserTypeEnum.ADMIN.getValue()).setTenantId(randomLongId());
        // mock 方法
        when(oauth2TokenApi.checkAccessToken(token)).thenReturn(accessToken);

        // 呼叫
        String username = jmReportTokenService.getUsername(token);
        // 斷言：返回 token 對應的使用者編號，並設定登入使用者
        assertEquals(String.valueOf(accessToken.getUserId()), username);
        assertEquals(accessToken.getUserId(), SecurityFrameworkUtils.getLoginUserId());
    }

    @Test
    public void testGetUsername_tokenInvalid() {
        // 準備引數：未登入
        String token = randomString();
        // mock 方法：token 無效
        when(oauth2TokenApi.checkAccessToken(token)).thenThrow(new ServiceException(UNAUTHORIZED));

        // 呼叫
        String username = jmReportTokenService.getUsername(token);
        // 斷言
        assertNull(username);
        assertNull(SecurityFrameworkUtils.getLoginUser());
    }

    @Test
    public void testGetTenantId_loggedIn() {
        // 準備引數：已登入
        Long tenantId = randomLongId();
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(randomLongId()).setTenantId(tenantId),
                new MockHttpServletRequest());

        // 呼叫
        String result = jmReportTokenService.getTenantId();
        // 斷言：返回登入使用者的租戶編號
        assertEquals(String.valueOf(tenantId), result);
    }

    @Test
    public void testGetTenantId_notLogin() {
        // 準備引數：未登入，租戶上下文有值，也不使用
        TenantContextHolder.setTenantId(randomLongId());

        // 呼叫
        String result = jmReportTokenService.getTenantId();
        // 斷言
        assertNull(result);
    }

}
