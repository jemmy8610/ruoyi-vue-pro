package cn.iocoder.yudao.module.report.framework.ureport2.core.web;

import cn.iocoder.yudao.framework.common.biz.infra.logger.ApiErrorLogCommonApi;
import cn.iocoder.yudao.framework.common.biz.infra.logger.dto.ApiErrorLogCreateReqDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.framework.web.core.handler.GlobalExceptionHandler;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import cn.iocoder.yudao.module.report.dal.redis.ureport2.UReport2FileVersionRedisDAO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.INTERNAL_SERVER_ERROR;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.UNAUTHORIZED;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.UREPORT2_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.UREPORT2_QUERY;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UReport2SecurityFilter} 的單元測試類，驗證檢視、設計許可權可存取的請求
 *
 * @author 芋道原始碼
 */
public class UReport2SecurityFilterTest extends BaseMockitoUnitTest {

    /**
     * 已儲存的報表：前端 _u=db: + 兩次 encodeURIComponent 的名稱，Servlet 解碼一次後的值
     */
    private static final String SAVED_FILE = "db:%E9%94%80%E5%94%AE%E6%8A%A5%E8%A1%A8";
    /**
     * 請求之前的租戶編號，與登入使用者的租戶不同
     */
    private static final Long OLD_TENANT_ID = 99L;
    /**
     * 異常日誌不能包含的敏感資料：token、範本內容中的資料來源密碼、JSON 請求體
     */
    private static final String FAKE_TOKEN = "fake-refresh-token-7f3a9c";
    private static final String FAKE_PASSWORD = "FakeDatasourcePassword42";
    private static final String FAKE_CONTENT = "<ureport><datasource name=\"demo\" type=\"jdbc\" username=\"root\" password=\""
            + FAKE_PASSWORD + "\"/></ureport>";
    private static final String FAKE_BODY_PASSWORD = "FakeJsonBodyPassword42";
    private static final String FAKE_BODY = "{\"password\":\"" + FAKE_BODY_PASSWORD + "\"}";

    private UReport2SecurityFilter filter;

    @Mock
    private SecurityFrameworkService securityFrameworkService;
    @Mock
    private GlobalExceptionHandler globalExceptionHandler;
    @Mock
    private TenantFrameworkService tenantFrameworkService;
    @Mock
    private UReport2FileVersionRedisDAO fileVersionRedisDAO;
    @Mock
    private ApiErrorLogCommonApi apiErrorLogApi;

    @BeforeEach
    public void setUp() {
        // 關閉多租戶，只驗證許可權
        filter = new UReport2SecurityFilter(securityFrameworkService, null, globalExceptionHandler);
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(1L).setTenantId(1L)
                .setUserType(UserTypeEnum.ADMIN.getValue()), new MockHttpServletRequest());
    }

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
        UReport2ReportDefinitionCache.clearPendingVersions();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // 預覽、分頁、列印
            "/ureport/preview", "/ureport/preview/", "/ureport/preview/loadData",
            "/ureport/preview/loadPrintPages", "/ureport/preview/loadPagePaper",
            // 匯出 Excel
            "/ureport/excel", "/ureport/excel/paging", "/ureport/excel/sheet",
            "/ureport/excel97", "/ureport/excel97/paging", "/ureport/excel97/sheet",
            // 匯出 PDF、PDF 線上列印
            "/ureport/pdf", "/ureport/pdf/show", "/ureport/pdf/newPaging",
            // 匯出 Word
            "/ureport/word",
            // 回傳圖表圖片
            "/ureport/chart/storeData"
    })
    public void testDoFilter_query_allowed(String uri) throws Exception {
        // mock 方法：只有檢視許可權
        mockPermissions(false, true);
        MockHttpServletRequest request = buildRequest(uri, SAVED_FILE);

        // 呼叫，並斷言
        assertAllowed(request);
    }

    @Test
    public void testDoFilter_query_allowedWithContextPath() throws Exception {
        // mock 方法：只有檢視許可權
        mockPermissions(false, true);
        MockHttpServletRequest request = buildRequest("/admin/ureport/preview", SAVED_FILE);
        request.setContextPath("/admin");

        // 呼叫，並斷言
        assertAllowed(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // 設計器：頁面、儲存、刪除、載入、指令碼驗證、設計中報表的預覽
            "/ureport/designer", "/ureport/designer/saveReportFile", "/ureport/designer/deleteReportFile",
            "/ureport/designer/loadReport", "/ureport/designer/loadReportProviders",
            "/ureport/designer/scriptValidation", "/ureport/designer/conditionScriptValidation",
            "/ureport/designer/parseDatasetName", "/ureport/designer/savePreviewData",
            // 資料來源：測試連線、執行 SQL、生成類
            "/ureport/datasource/testConnection", "/ureport/datasource/previewData",
            "/ureport/datasource/buildDatabaseTables", "/ureport/datasource/buildFields",
            "/ureport/datasource/buildClass", "/ureport/datasource/loadBuildinDatasources",
            "/ureport/datasource/loadMethods",
            // 其它的設計功能
            "/ureport/import", "/ureport/searchFormDesigner", "/ureport/image", "/ureport/res/designer.html",
            // 白名單 Action 的其它方法，例如說 execute 會被反射呼叫
            "/ureport/preview/execute", "/ureport/chart", "/ureport/excel/buildExcel", "/ureport/pdf/buildPdf",
            "/ureport/word/buildWord",
            // 不存在的 Action
            "/ureport", "/ureport/", "/ureport/unknown", "/ureport/unknown/loadData",
            // 大小寫、編碼、路徑引數、多餘的斜槓：與 UReportServlet 的分發結果不一致，不能放行
            "/ureport/Preview", "/ureport/PREVIEW/loadData", "/ureport/preview/LoadData",
            "/ureport/%70review", "/ureport/preview%2FloadData", "/ureport/preview/load%44ata",
            "/ureport/preview;jsessionid=1", "/ureport/preview/loadData;a=b",
            "/ureport/preview/loadData/", "/ureport//preview", "/ureport/preview/../designer",
            "/ureport/pdf/newPaging/x", "/ureport/excel97x"
    })
    public void testDoFilter_query_forbiddenAction(String uri) throws Exception {
        // mock 方法：只有檢視許可權
        mockPermissions(false, true);
        MockHttpServletRequest request = buildRequest(uri, SAVED_FILE);

        // 呼叫，並斷言
        assertForbidden(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // 空
            "",
            // 設計器中未儲存的報表：直接傳遞、編碼後傳遞
            "p", "%70", "%2570",
            // 其它的報表來源、大小寫不一致、編碼後的字首
            "file:demo.ureport.xml", "classpath:demo.ureport.xml", "DB:demo", "Db:demo",
            "%64b:demo", "db%3Ademo", " db:demo"
    })
    public void testDoFilter_query_forbiddenFile(String file) throws Exception {
        // mock 方法：只有檢視許可權
        mockPermissions(false, true);
        MockHttpServletRequest request = buildRequest("/ureport/preview", file);

        // 呼叫，並斷言
        assertForbidden(request);
    }

    @Test
    public void testDoFilter_query_forbiddenWithoutFile() throws Exception {
        // mock 方法：只有檢視許可權
        mockPermissions(false, true);
        MockHttpServletRequest request = buildRequest("/ureport/pdf/newPaging", null);

        // 呼叫，並斷言
        assertForbidden(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/ureport/designer", "/ureport/designer/saveReportFile", "/ureport/designer/savePreviewData",
            "/ureport/datasource/testConnection", "/ureport/import", "/ureport/preview"
    })
    public void testDoFilter_design_allowed(String uri) throws Exception {
        // mock 方法：只有設計許可權
        mockPermissions(true, false);
        // 設計許可權可存取設計中的報表
        MockHttpServletRequest request = buildRequest(uri, "p");

        // 呼叫，並斷言
        assertAllowed(request);
    }

    @Test
    public void testDoFilter_noPermission() throws Exception {
        // mock 方法：沒有任何許可權
        mockPermissions(false, false);
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);

        // 呼叫，並斷言
        assertForbidden(request);
    }

    @Test
    public void testDoFilter_notLogin() throws Exception {
        // 準備引數：未登入
        SecurityContextHolder.clearContext();
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);

        // 呼叫，並斷言：不放行，也不驗證許可權
        assertRejected(request, UNAUTHORIZED.getCode());
        verify(securityFrameworkService, never()).hasPermission(any());
    }

    @Test
    public void testDoFilter_notAdmin() throws Exception {
        // 準備引數：非管理後台使用者
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(1L).setTenantId(1L)
                .setUserType(UserTypeEnum.MEMBER.getValue()), new MockHttpServletRequest());
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);

        // 呼叫，並斷言：不放行，也不驗證許可權
        assertRejected(request, FORBIDDEN.getCode());
        verify(securityFrameworkService, never()).hasPermission(any());
    }

    @Test
    public void testDoFilter_tenantIdNull() throws Exception {
        // 準備引數：開啟多租戶，登入使用者未關聯租戶，並設定請求之前的租戶上下文
        filter = new UReport2SecurityFilter(securityFrameworkService, tenantFrameworkService, globalExceptionHandler);
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(1L)
                .setUserType(UserTypeEnum.ADMIN.getValue()), new MockHttpServletRequest());
        TenantContextHolder.setTenantId(OLD_TENANT_ID);
        TenantContextHolder.setIgnore(true);
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);

        // 呼叫，並斷言：不放行，也不驗證租戶、許可權
        assertRejected(request, BAD_REQUEST.getCode());
        verify(tenantFrameworkService, never()).validTenant(any());
        verify(securityFrameworkService, never()).hasPermission(any());
        // 斷言：恢復請求之前的租戶上下文
        assertEquals(OLD_TENANT_ID, TenantContextHolder.getTenantId());
        assertTrue(TenantContextHolder.isIgnore());
    }

    @ParameterizedTest
    @CsvSource({
            // tenant-id Header、tenantId 引數，與登入使用者的租戶（1）不一致；為空表示不傳遞
            "2,", ",2", "1,2", "2,1"
    })
    public void testDoFilter_tenantMismatch(String headerTenantId, String paramTenantId) throws Exception {
        // 準備引數：開啟多租戶，並設定請求之前的租戶上下文
        filter = new UReport2SecurityFilter(securityFrameworkService, tenantFrameworkService, globalExceptionHandler);
        TenantContextHolder.setTenantId(OLD_TENANT_ID);
        TenantContextHolder.setIgnore(true);
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);
        if (headerTenantId != null) {
            request.addHeader(WebFrameworkUtils.HEADER_TENANT_ID, headerTenantId);
        }
        if (paramTenantId != null) {
            request.addParameter("tenantId", paramTenantId);
        }

        // 呼叫，並斷言：不放行，也不驗證租戶、許可權
        assertRejected(request, FORBIDDEN.getCode());
        verify(tenantFrameworkService, never()).validTenant(any());
        verify(securityFrameworkService, never()).hasPermission(any());
        // 斷言：恢復請求之前的租戶上下文
        assertEquals(OLD_TENANT_ID, TenantContextHolder.getTenantId());
        assertTrue(TenantContextHolder.isIgnore());
    }

    @Test
    public void testDoFilter_tenantMatched() throws Exception {
        // 準備引數：開啟多租戶，並設定請求之前的租戶上下文；tenant-id Header、tenantId 引數與登入使用者的租戶一致
        filter = new UReport2SecurityFilter(securityFrameworkService, tenantFrameworkService, globalExceptionHandler);
        TenantContextHolder.setTenantId(OLD_TENANT_ID);
        TenantContextHolder.setIgnore(true);
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);
        request.addHeader(WebFrameworkUtils.HEADER_TENANT_ID, "1");
        request.addParameter("tenantId", "1");
        // mock 方法：只有檢視許可權；記錄過濾鏈執行時的租戶上下文
        mockPermissions(false, true);
        FilterChain chain = mock(FilterChain.class);
        AtomicReference<Long> chainTenantId = new AtomicReference<>();
        AtomicReference<Boolean> chainIgnore = new AtomicReference<>();
        doAnswer(invocation -> {
            chainTenantId.set(TenantContextHolder.getTenantId());
            chainIgnore.set(TenantContextHolder.isIgnore());
            return null;
        }).when(chain).doFilter(any(), any());

        // 呼叫
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        // 斷言：驗證租戶後放行，過濾鏈在登入使用者的租戶下執行
        verify(tenantFrameworkService).validTenant(eq(1L));
        verify(chain).doFilter(any(UReport2SessionRequestWrapper.class), any());
        assertEquals(1L, chainTenantId.get());
        assertFalse(chainIgnore.get());
        // 斷言：恢復請求之前的租戶上下文
        assertEquals(OLD_TENANT_ID, TenantContextHolder.getTenantId());
        assertTrue(TenantContextHolder.isIgnore());
    }

    @Test
    public void testDoFilter_permissionException() throws Exception {
        // 準備引數：開啟多租戶，並設定請求之前的租戶上下文
        filter = new UReport2SecurityFilter(securityFrameworkService, tenantFrameworkService, globalExceptionHandler);
        TenantContextHolder.setTenantId(OLD_TENANT_ID);
        TenantContextHolder.setIgnore(true);
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);
        // mock 方法：許可權驗證異常，例如說查詢使用者許可權的 RPC 呼叫失敗；異常之前，已在登入使用者的租戶下讀取範本快取，記錄了待寫入的版本號
        IllegalStateException exception = new IllegalStateException("許可權服務不可用");
        when(securityFrameworkService.hasPermission(UREPORT2_DESIGN)).thenAnswer(invocation -> {
            assertEquals(1L, TenantContextHolder.getTenantId());
            assertNull(new UReport2ReportDefinitionCache(fileVersionRedisDAO).getReportDefinition("db:demo.ureport.xml"));
            assertNotNull(getPendingVersions().get());
            throw exception;
        });
        when(globalExceptionHandler.allExceptionHandler(any(), same(exception)))
                .thenReturn(CommonResult.error(INTERNAL_SERVER_ERROR));

        // 呼叫
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        // 斷言：不放行，返回 GlobalExceptionHandler 處理的結果
        assertNull(chain.getRequest());
        CommonResult<?> result = JsonUtils.parseObject(response.getContentAsString(), CommonResult.class);
        assertNotNull(result);
        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());
        // 斷言：清理待寫入的版本號，恢復請求之前的租戶上下文
        assertNull(getPendingVersions().get());
        assertEquals(OLD_TENANT_ID, TenantContextHolder.getTenantId());
        assertTrue(TenantContextHolder.isIgnore());
    }

    @Test
    public void testDoFilter_chainException() throws Exception {
        // 準備引數：開啟多租戶，並設定請求之前的租戶上下文
        filter = new UReport2SecurityFilter(securityFrameworkService, tenantFrameworkService, globalExceptionHandler);
        TenantContextHolder.setTenantId(OLD_TENANT_ID);
        TenantContextHolder.setIgnore(true);
        MockHttpServletRequest request = buildRequest("/ureport/preview", SAVED_FILE);
        // mock 方法：只有檢視許可權；後續的過濾鏈異常，例如說匯出時寫入響應失敗
        mockPermissions(false, true);
        FilterChain chain = mock(FilterChain.class);
        IOException exception = new IOException("匯出失敗");
        doThrow(exception).when(chain).doFilter(any(), any());

        // 呼叫，並斷言：過濾鏈的異常原樣丟擲，不經過許可權驗證的異常處理
        assertSame(exception, assertThrows(IOException.class,
                () -> filter.doFilter(request, new MockHttpServletResponse(), chain)));
        verify(globalExceptionHandler, never()).allExceptionHandler(any(), any());
        // 斷言：恢復請求之前的租戶上下文
        assertEquals(OLD_TENANT_ID, TenantContextHolder.getTenantId());
        assertTrue(TenantContextHolder.isIgnore());
    }

    @Test
    public void testDoFilter_permissionException_errorLogWithoutSensitiveData() throws Exception {
        // 準備引數：使用真實的 GlobalExceptionHandler，記錄異常日誌
        filter = new UReport2SecurityFilter(securityFrameworkService, null,
                new GlobalExceptionHandler("test", apiErrorLogApi));
        MockHttpServletRequest request = buildSensitiveRequest();
        // mock 方法：許可權驗證異常
        when(securityFrameworkService.hasPermission(UREPORT2_DESIGN)).thenThrow(new IllegalStateException("許可權服務不可用"));

        // 呼叫，並斷言
        assertErrorLogWithoutSensitiveData(request);
    }

    @Test
    public void testDoFilter_tenantException_errorLogWithoutSensitiveData() throws Exception {
        // 準備引數：開啟多租戶，使用真實的 GlobalExceptionHandler，記錄異常日誌
        filter = new UReport2SecurityFilter(securityFrameworkService, tenantFrameworkService,
                new GlobalExceptionHandler("test", apiErrorLogApi));
        MockHttpServletRequest request = buildSensitiveRequest();
        // mock 方法：租戶驗證異常
        doThrow(new IllegalStateException("租戶服務不可用")).when(tenantFrameworkService).validTenant(eq(1L));

        // 呼叫，並斷言
        assertErrorLogWithoutSensitiveData(request);
    }

    /**
     * 構建包含敏感資料的請求：設計器儲存範本，引數包含 token、範本內容，並帶有 JSON 請求體
     */
    private static MockHttpServletRequest buildSensitiveRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/ureport/designer/saveReportFile");
        request.addParameter("token", FAKE_TOKEN);
        request.addParameter("tenantId", "1");
        request.addParameter("_u", SAVED_FILE);
        request.addParameter("content", FAKE_CONTENT);
        request.setContentType("application/json");
        request.setContent(FAKE_BODY.getBytes(StandardCharsets.UTF_8));
        // 登入使用者：與 TokenAuthenticationFilter 一致，記錄在請求屬性中；GlobalExceptionHandler 記錄日誌時讀取
        WebFrameworkUtils.setLoginUserId(request, 1L);
        WebFrameworkUtils.setLoginUserType(request, UserTypeEnum.ADMIN.getValue());
        return request;
    }

    private void assertErrorLogWithoutSensitiveData(MockHttpServletRequest request) throws Exception {
        // 呼叫
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        // 斷言：不放行，返回系統異常
        assertNull(chain.getRequest());
        CommonResult<?> result = JsonUtils.parseObject(response.getContentAsString(), CommonResult.class);
        assertNotNull(result);
        assertEquals(INTERNAL_SERVER_ERROR.getCode(), result.getCode());

        // 斷言：記錄了異常日誌，保留 URL、請求方法、登入使用者等定位資訊
        ArgumentCaptor<ApiErrorLogCreateReqDTO> errorLogCaptor = ArgumentCaptor.forClass(ApiErrorLogCreateReqDTO.class);
        verify(apiErrorLogApi).createApiErrorLogAsync(errorLogCaptor.capture());
        ApiErrorLogCreateReqDTO errorLog = errorLogCaptor.getValue();
        assertEquals("/ureport/designer/saveReportFile", errorLog.getRequestUrl());
        assertEquals("POST", errorLog.getRequestMethod());
        assertEquals(1L, errorLog.getUserId());
        assertEquals(UserTypeEnum.ADMIN.getValue(), errorLog.getUserType());
        // 斷言：異常日誌不包含請求引數、請求體中的敏感資料
        String errorLogJson = JsonUtils.toJsonString(errorLog);
        assertFalse(errorLogJson.contains(FAKE_TOKEN), errorLogJson);
        assertFalse(errorLogJson.contains(FAKE_PASSWORD), errorLogJson);
        assertFalse(errorLogJson.contains(FAKE_BODY_PASSWORD), errorLogJson);

        // 斷言：原請求未改變，引數、請求體仍可讀取
        assertEquals(FAKE_TOKEN, request.getParameter("token"));
        assertEquals(FAKE_CONTENT, request.getParameter("content"));
        assertEquals(FAKE_BODY, StreamUtils.copyToString(request.getInputStream(), StandardCharsets.UTF_8));
    }

    private void mockPermissions(boolean design, boolean query) {
        lenient().when(securityFrameworkService.hasPermission(UREPORT2_DESIGN)).thenReturn(design);
        lenient().when(securityFrameworkService.hasPermission(UREPORT2_QUERY)).thenReturn(query);
    }

    private static MockHttpServletRequest buildRequest(String uri, String file) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        if (file != null) {
            request.addParameter("_u", file);
        }
        return request;
    }

    private void assertAllowed(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertInstanceOf(UReport2SessionRequestWrapper.class, chain.getRequest(),
                () -> "應放行：" + request.getRequestURI());
        assertEquals("", response.getContentAsString());
    }

    private static ThreadLocal<?> getPendingVersions() {
        return (ThreadLocal<?>) ReflectionTestUtils.getField(UReport2ReportDefinitionCache.class, "PENDING_VERSIONS");
    }

    private void assertForbidden(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertNull(chain.getRequest(), () -> "應拒絕：" + request.getRequestURI());
        CommonResult<?> result = JsonUtils.parseObject(response.getContentAsString(), CommonResult.class);
        assertNotNull(result);
        assertEquals(FORBIDDEN.getCode(), result.getCode());
    }

    private void assertRejected(MockHttpServletRequest request, Integer code) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertNull(chain.getRequest());
        CommonResult<?> result = JsonUtils.parseObject(response.getContentAsString(), CommonResult.class);
        assertNotNull(result);
        assertEquals(code, result.getCode());
    }

}
