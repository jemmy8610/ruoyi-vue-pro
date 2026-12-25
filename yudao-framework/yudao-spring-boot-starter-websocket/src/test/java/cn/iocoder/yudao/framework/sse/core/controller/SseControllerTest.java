package cn.iocoder.yudao.framework.sse.core.controller;

import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.sse.config.SseProperties;
import cn.iocoder.yudao.framework.sse.core.session.SseConnection;
import cn.iocoder.yudao.framework.sse.core.session.SseEmitterSessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * {@link SseController} 的單元測試
 *
 * @author 芋道原始碼
 */
public class SseControllerTest {

    private SseEmitterSessionManager sessionManager;
    private MockMvc mockMvc;

    @BeforeEach
    public void setUp() {
        sessionManager = new SseEmitterSessionManager(1000L);
        mockMvc = MockMvcBuilders.standaloneSetup(new SseController(sessionManager, new SseProperties()))
                .addPlaceholderValue("yudao.sse.path", "/infra/sse").build();
    }

    @AfterEach
    public void tearDown() {
        sessionManager.shutdown();
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testConnect_success() throws Exception {
        // mock 方法：登入使用者
        login(1L, 1, 100L);

        // 呼叫：請求引數、tenant-id 請求頭中偽造的使用者型別與租戶，應被忽略
        MvcResult result = mockMvc.perform(get("/infra/sse/connect")
                        .param("clientId", "tab-1").param("userType", "2").param("tenantId", "999")
                        .header("tenant-id", "999").header("Last-Event-ID", "E0"))
                .andExpect(request().asyncStarted())
                .andExpect(status().isOk())
                .andReturn();
        // 斷言：響應頭
        assertEquals("text/event-stream;charset=UTF-8", result.getResponse().getContentType());
        assertEquals("no-cache, no-transform", result.getResponse().getHeader("Cache-Control"));
        assertEquals("no", result.getResponse().getHeader("X-Accel-Buffering"));
        assertEquals("keep-alive", result.getResponse().getHeader("Connection"));
        // 斷言：首幀為 connected
        String body = result.getResponse().getContentAsString();
        assertTrue(body.startsWith("retry:5000\nevent:connected\ndata:"), body);
        // 斷言：連線的租戶、使用者型別取自 LoginUser
        SseConnection connection = sessionManager.getConnections().iterator().next();
        assertTrue(body.contains(connection.getConnectionId()));
        assertEquals(1L, connection.getTenantId());
        assertEquals(1, connection.getUserType());
        assertEquals(100L, connection.getUserId());
        assertEquals("tab-1", connection.getClientId());
        assertNotNull(connection.getExpiresTime());
    }

    @Test
    public void testConnect_notLogin() throws Exception {
        // 呼叫，並斷言
        mockMvc.perform(get("/infra/sse/connect")).andExpect(status().isUnauthorized());
        assertEquals(0, sessionManager.getConnectionCount());
    }

    @Test
    public void testConnect_invalidClientId() throws Exception {
        // mock 方法：登入使用者
        login(1L, 1, 100L);

        // 呼叫，並斷言
        mockMvc.perform(get("/infra/sse/connect").param("clientId", "bad id\n"))
                .andExpect(status().isBadRequest());
        assertEquals(0, sessionManager.getConnectionCount());
    }

    @Test
    public void testConnect_shutdown() throws Exception {
        // mock 方法：登入使用者，服務停機中
        login(1L, 1, 100L);
        sessionManager.shutdown();

        // 呼叫，並斷言
        mockMvc.perform(get("/infra/sse/connect")).andExpect(status().isServiceUnavailable());
        assertEquals(0, sessionManager.getConnectionCount());
    }

    @Test
    public void testClose_success() throws Exception {
        // 準備引數
        login(1L, 1, 100L);
        mockMvc.perform(get("/infra/sse/connect")).andExpect(request().asyncStarted());
        SseConnection connection = sessionManager.getConnections().iterator().next();

        // 呼叫，並斷言
        mockMvc.perform(post("/infra/sse/close").param("connectionId", connection.getConnectionId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").value(true));
        assertNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testClose_otherUser() throws Exception {
        // 準備引數
        login(1L, 1, 100L);
        mockMvc.perform(get("/infra/sse/connect")).andExpect(request().asyncStarted());
        SseConnection connection = sessionManager.getConnections().iterator().next();

        // 呼叫，並斷言：同編號、不同租戶的使用者
        login(2L, 1, 100L);
        mockMvc.perform(post("/infra/sse/close").param("connectionId", connection.getConnectionId()))
                .andExpect(jsonPath("$.code").value(403));
        // 呼叫，並斷言：同租戶、不同使用者
        login(1L, 1, 101L);
        mockMvc.perform(post("/infra/sse/close").param("connectionId", connection.getConnectionId()))
                .andExpect(jsonPath("$.code").value(403));
        assertNotNull(sessionManager.getConnection(connection.getConnectionId()));
    }

    @Test
    public void testClose_notExists() throws Exception {
        // mock 方法：登入使用者
        login(1L, 1, 100L);

        // 呼叫，並斷言
        mockMvc.perform(post("/infra/sse/close").param("connectionId", "sse:not-exists"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").value(false));
    }

    @Test
    public void testMaskToken() {
        // 呼叫，並斷言：query 脫敏
        assertEquals("clientId=a&token=***", SseController.maskTokenQuery("clientId=a&token=abc123"));
        assertEquals("token=***&clientId=a", SseController.maskTokenQuery("token=abc123&clientId=a"));
        assertEquals("access_token=***", SseController.maskTokenQuery("access_token=abc"));
        assertEquals("mytoken=abc", SseController.maskTokenQuery("mytoken=abc"));

        // 準備引數
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/infra/sse/connect");
        request.setQueryString("token=secret&clientId=tab");
        // 呼叫，並斷言：完整請求地址脫敏
        assertEquals("/infra/sse/connect?token=***&clientId=tab", SseController.maskToken(request));
    }

    private static void login(Long tenantId, Integer userType, Long userId) {
        LoginUser loginUser = new LoginUser().setTenantId(tenantId).setUserType(userType).setId(userId)
                .setExpiresTime(LocalDateTime.now().plusHours(1));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, Collections.emptyList()));
    }

}
