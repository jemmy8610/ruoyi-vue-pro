package cn.iocoder.yudao.module.report.controller.admin.ajreport.share;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.biz.infra.logger.ApiErrorLogCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCheckRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import cn.iocoder.yudao.framework.security.config.SecurityProperties;
import cn.iocoder.yudao.framework.security.config.YudaoWebSecurityConfigurerAdapter;
import cn.iocoder.yudao.framework.security.core.filter.TokenAuthenticationFilter;
import cn.iocoder.yudao.framework.security.core.handler.AccessDeniedHandlerImpl;
import cn.iocoder.yudao.framework.security.core.handler.AuthenticationEntryPointImpl;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.config.YudaoTenantAutoConfiguration;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.tenant.core.web.TenantContextWebFilter;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.framework.web.config.WebProperties;
import cn.iocoder.yudao.framework.web.config.YudaoWebAutoConfiguration;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import cn.iocoder.yudao.framework.web.core.handler.GlobalExceptionHandler;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareInfoRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjSharePrintReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjSharePrintRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties;
import cn.iocoder.yudao.module.report.framework.security.config.SecurityConfiguration;
import cn.iocoder.yudao.module.report.service.ajreport.document.AjDocumentService;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import cn.iocoder.yudao.module.report.service.ajreport.print.AjPrintService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareAccessService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.context.annotation.AnnotationConfigUtils;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.config.annotation.DelegatingWebMvcConfiguration;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.BAD_REQUEST;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.UNAUTHORIZED;
import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_SHARE_LINK_INVALID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * {@link AjShareAccessController} 的單元測試
 *
 * 「介面方法」分組的用例同宿主 OAuth2OpenControllerTest：直接呼叫介面方法，服務用 Mock。資料報表（Excel、Word、PDF）共用 document 開頭的四個匿名介面，
 * 訪問權杖驗證 validateDocumentAccess 是它們的門閂，每個用例都顯式給出透過或拒絕：拒絕時不查內容、不取數、不寫檔案；
 * 透過時下游只按驗證權杖時確認的那一行報表的編號和型別取內容，並在分享所屬的租戶下執行。
 * 權杖本身（簽名、過期、撤銷、報表重建）見 AjShareAccessServiceImplTest，真實取數鏈路見文件域的匿名分享測試
 *
 * HTTP 用例掛上宿主真實的過濾鏈：YudaoWebSecurityConfigurerAdapter（@PermitAll 免登入）、TenantSecurityWebFilter（@TenantIgnore 免租戶）
 * 和 /admin-api 字首，異常同樣交給宿主 GlobalExceptionHandler 轉成 CommonResult；驗證不帶登入權杖、不帶租戶頭的請求能進入匿名介面，
 * 同樣的請求訪問管理端分享介面被拒絕；請求體按 @Valid 驗證；缺少訪問權杖時由權杖驗證拒絕。
 * 租戶只取自分享記錄：帶其它租戶的請求頭、已登入其它租戶的使用者開啟分享，都在分享所屬的租戶下執行
 *
 * @author 芋道原始碼
 */
public class AjShareAccessControllerTest extends BaseMockitoUnitTest {

    /**
     * 分享所屬的租戶
     */
    private static final Long SHARE_TENANT_ID = 2L;
    /**
     * 其它租戶：請求頭、登入使用者所在的租戶
     */
    private static final Long OTHER_TENANT_ID = 1L;
    /**
     * 權杖驗證透過的報表編號：下游一律按它取內容
     */
    private static final Long EXCEL_ID = 11L;
    private static final Long WORD_ID = 22L;
    private static final Long PDF_ID = 33L;
    private static final Long PRINT_ID = 7L;
    private static final String API_PREFIX = "/admin-api/report/aj/share-access";
    /**
     * 資料報表匿名詳情、預覽響應的全部欄位（白名單）：不含編號、版本號、審計時間
     */
    private static final Set<String> PUBLIC_KEYS = new HashSet<>(Arrays.asList(
            "reportName", "reportType", "reportCode", "setCodes", "setParam", "content"));

    @InjectMocks
    private AjShareAccessController controller;

    @Mock
    private AjShareAccessService shareAccessService;
    @Mock
    private AjDocumentService documentService;
    @Mock
    private AjReportService reportService;
    @Mock
    private AjPrintService printService;
    @Mock
    private OAuth2TokenCommonApi oauth2TokenApi;

    /**
     * 權杖驗證時所在的租戶：介面按分享記錄定位租戶後切換
     */
    private final List<Long> tenantIdsInGate = new ArrayList<>();

    /**
     * HTTP 用例手工建立的 Spring 上下文，用例結束後關閉
     */
    private final List<GenericWebApplicationContext> contexts = new ArrayList<>();

    @AfterEach
    public void tearDown() {
        contexts.forEach(GenericWebApplicationContext::close);
    }

    // ========== 介面方法 ==========

    @Test
    public void testDocument_invalidToken_rejectedBeforeContent() {
        // 權杖無效、過期，或分享已撤銷、已過期：統一“連結已失效”，不查內容、不取數、不寫檔案
        // mock 方法：按權杖定位租戶時一律丟擲連結失效異常
        when(shareAccessService.getTenantIdByAccessToken(any())).thenThrow(exception(AJ_SHARE_LINK_INVALID));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // 呼叫，並斷言異常：匯出、詳情、預覽、列印四個介面（含權杖為空）均被拒絕
        assertServiceException(() -> controller.exportDocument("bad-token", exportReq(), response), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.exportDocument(null, exportReq(), response), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.getDocument("bad-token"), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.previewDocument("bad-token", exportReq()), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.printDocument("bad-token", exportReq(), response), AJ_SHARE_LINK_INVALID);

        // 斷言：沒有查內容，也沒有寫檔案
        verify(shareAccessService, never()).validateDocumentAccess(any());
        verify(shareAccessService, never()).validateAccess(any(), any());
        verifyNoInteractions(documentService, reportService);
        assertEquals(0, response.getContentAsByteArray().length);
        assertNull(response.getHeader("Content-Disposition"));
    }

    @Test
    public void testExportDocument_validToken() throws Exception {
        // mock 方法：權杖有效，匯出返回預置的檔案
        mockValidToken("good-token");
        when(documentService.exportDocumentForShare(EXCEL_ID, "excel", "{\"sales\":{\"year\":\"2026\"}}", "excel"))
                .thenReturn(new AjDocumentExportBO("銷售報表.xlsx", new byte[]{1, 2},
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // 呼叫
        controller.exportDocument("good-token", exportReq(), response);

        // 報表編號、型別只取自驗證權杖時確認的報表（請求體沒有、也不接受報表編碼和型別）；在分享所屬的租戶下執行
        verify(documentService).exportDocumentForShare(EXCEL_ID, "excel", "{\"sales\":{\"year\":\"2026\"}}", "excel");
        assertEquals(Collections.singletonList(SHARE_TENANT_ID), tenantIdsInGate);
        // 檔案：型別、檔名（UTF-8 編碼）、長度都在寫出內容前設定
        assertArrayEquals(new byte[]{1, 2}, response.getContentAsByteArray());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", response.getContentType());
        assertEquals("attachment;filename=" + HttpUtils.encodeUtf8("銷售報表.xlsx"), response.getHeader("Content-Disposition"));
        assertEquals(2, response.getContentLength());
    }

    @Test
    public void testGetAndPreviewDocument_validToken() {
        // mock 方法：權杖有效，已儲存的 Excel 與共用的預覽結果
        mockValidToken("good-token");
        mockSavedExcel();
        when(documentService.previewDocumentForShare(EXCEL_ID, "excel", null)).thenReturn(adminPreview());

        // 詳情：內容同管理端，帶報表名稱、型別
        AjShareDocumentRespVO detail = controller.getDocument("good-token").getData();
        assertEquals("[]", detail.getContent());
        assertEquals(Collections.singletonList("sales"), detail.getSetCodes());
        assertEquals("{}", detail.getSetParam());
        assertEquals("銷售報表", detail.getReportName());
        assertEquals("excel", detail.getReportType());
        // 預覽：內容取自共用的預覽結果；請求體可省略
        AjShareDocumentRespVO preview = controller.previewDocument("good-token", null).getData();
        assertEquals("[{\"name\":\"展開後\"}]", preview.getContent());
        assertEquals("{\"sales\":{}}", preview.getSetParam());
        assertEquals("銷售報表", preview.getReportName());
        // 還沒儲存過內容：返回空
        when(documentService.getDocumentForShare(EXCEL_ID, "excel")).thenReturn(null);
        assertNull(controller.getDocument("good-token").getData());
        assertEquals(Arrays.asList(SHARE_TENANT_ID, SHARE_TENANT_ID, SHARE_TENANT_ID), tenantIdsInGate);
    }

    // ========== HTTP：宿主過濾鏈 ==========

    @Test
    public void testHttp_anonymousOnlyShareAccess() throws Exception {
        // mock 方法：權杖有效、已儲存的 Excel，驗碼返回權杖
        mockValidToken("good-token");
        mockSavedExcel();
        when(shareAccessService.getTenantIdByShareCode("code1")).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.verify(any())).thenReturn(new AjShareVerifyRespVO("token", 900));
        // 準備引數：掛載宿主過濾鏈的 MockMvc（預設配置）
        MockMvc mvc = buildMockMvc(null);

        // 不帶登入權杖、租戶頭：匿名介面放行，交給訪問權杖驗證；響應只有公開欄位，不含編號、版本號、審計時間
        //（下游返回的物件帶著編號、版本號、審計時間，見 mockSavedExcel：由匿名響應物件的欄位白名單擋住）
        JSONObject detail = perform(mvc, get(API_PREFIX + "/document").header("Aj-Share-Token", "good-token"));
        assertEquals(0, detail.getIntValue("code"), detail.toJSONString());
        assertEquals(PUBLIC_KEYS, detail.getJSONObject("data").keySet());
        assertEquals(Collections.singletonList(SHARE_TENANT_ID), tenantIdsInGate);
        JSONObject verify = perform(mvc, post(API_PREFIX + "/verify")
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"code1\",\"password\":\"abcd\"}"));
        assertEquals("token", verify.getJSONObject("data").getString("accessToken"));

        // 同樣的匿名請求訪問管理端分享介面：未登入
        JSONObject page = perform(mvc, get("/admin-api/report/aj/share/page"));
        assertEquals(UNAUTHORIZED.getCode().intValue(), page.getIntValue("code"), page.toJSONString());
    }

    @Test
    public void testHttp_requestValidation() throws Exception {
        // 準備引數：掛載宿主過濾鏈的 MockMvc（預設配置）
        MockMvc mvc = buildMockMvc(null);

        // 分享編碼為空、查詢引數超長：按 @Valid 拒絕，不進入權杖驗證和取數
        JSONObject verify = perform(mvc, post(API_PREFIX + "/verify").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"\"}"));
        assertEquals(BAD_REQUEST.getCode().intValue(), verify.getIntValue("code"), verify.toJSONString());
        assertTrue(verify.getString("msg").contains("分享編碼不能為空"), verify.toJSONString());
        String longParam = "{\"setParam\":\"" + StrUtil.repeat('a', 8193) + "\"}";
        for (String path : Arrays.asList("/document-preview", "/document-export", "/document-print")) {
            JSONObject result = perform(mvc, post(API_PREFIX + path).header("Aj-Share-Token", "good-token")
                    .contentType(MediaType.APPLICATION_JSON).content(longParam));
            assertEquals(BAD_REQUEST.getCode().intValue(), result.getIntValue("code"), result.toJSONString());
            assertTrue(result.getString("msg").contains("查詢引數長度不能超過 8192"), result.toJSONString());
        }

        // 斷言：驗證失敗的請求沒有進入業務服務
        verifyNoInteractions(shareAccessService, documentService);
    }

    @Test
    public void testHttp_tokenHeaderFromConfig() throws Exception {
        // 準備引數：沒有權杖時權杖驗證拒絕；請求頭名取自配置 yudao.report.ajreport.share.token-header，不配置時是前端使用的 Aj-Share-Token
        when(shareAccessService.getTenantIdByAccessToken(isNull())).thenThrow(exception(AJ_SHARE_LINK_INVALID));
        // mock 方法：預設權杖和自定義權杖均驗證透過
        mockValidToken("good-token");
        mockValidToken("custom-token");
        MockMvc defaultMvc = buildMockMvc(null);

        // 沒有請求頭：權杖為空，定位租戶時即拒絕，不查內容
        JSONObject missing = perform(defaultMvc, get(API_PREFIX + "/document"));
        assertEquals(AJ_SHARE_LINK_INVALID.getCode().intValue(), missing.getIntValue("code"), missing.toJSONString());
        verify(shareAccessService, never()).validateDocumentAccess(isNull());
        verifyNoInteractions(documentService, reportService);
        // 預設請求頭
        // 呼叫，並斷言：預設請求頭攜帶權杖時透過
        assertEquals(0, perform(defaultMvc, get(API_PREFIX + "/document").header("Aj-Share-Token", "good-token")).getIntValue("code"));
        verify(shareAccessService).validateDocumentAccess("good-token");

        // 配置了其他請求頭：按配置的請求頭取權杖，預設請求頭不再生效
        MockMvc customMvc = buildMockMvc("X-Share-Token");
        assertEquals(0, perform(customMvc, get(API_PREFIX + "/document").header("X-Share-Token", "custom-token")
                .header("Aj-Share-Token", "ignored")).getIntValue("code"));
        verify(shareAccessService).validateDocumentAccess("custom-token");
        verify(shareAccessService, never()).validateDocumentAccess("ignored");
    }

    @Test
    public void testHttp_otherTenantHeader_usesShareTenant() throws Exception {
        // mock 方法：分享屬於 SHARE_TENANT_ID，記錄基本資訊、權杖驗證時所在的租戶
        mockValidToken("good-token");
        mockSavedExcel();
        when(shareAccessService.getTenantIdByShareCode("code1")).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.getShareInfo("code1")).thenAnswer(invocation -> {
            tenantIdsInGate.add(TenantContextHolder.getTenantId());
            return new AjShareInfoRespVO("excel", "銷售報表", false);
        });
        MockMvc mvc = buildMockMvc(null);

        // 匿名請求帶著其它租戶的請求頭：不採用請求頭，按分享記錄的租戶執行
        JSONObject info = perform(mvc, get(API_PREFIX + "/get").param("code", "code1")
                .header("tenant-id", OTHER_TENANT_ID));
        assertEquals(0, info.getIntValue("code"), info.toJSONString());
        JSONObject detail = perform(mvc, get(API_PREFIX + "/document").header("Aj-Share-Token", "good-token")
                .header("tenant-id", OTHER_TENANT_ID));
        assertEquals(0, detail.getIntValue("code"), detail.toJSONString());
        assertEquals(Arrays.asList(SHARE_TENANT_ID, SHARE_TENANT_ID), tenantIdsInGate);
        // 請求結束後，不殘留切換的租戶
        assertNull(TenantContextHolder.getTenantId());
    }

    @Test
    public void testHttp_loginUserOfOtherTenant_usesShareTenant() throws Exception {
        // mock 方法：登入使用者屬於 OTHER_TENANT_ID，分享屬於 SHARE_TENANT_ID
        mockValidToken("good-token");
        mockSavedExcel();
        OAuth2AccessTokenCheckRespDTO accessToken = new OAuth2AccessTokenCheckRespDTO();
        accessToken.setUserId(100L);
        accessToken.setUserType(UserTypeEnum.ADMIN.getValue());
        accessToken.setTenantId(OTHER_TENANT_ID);
        when(oauth2TokenApi.checkAccessToken("login-token")).thenReturn(accessToken);
        MockMvc mvc = buildMockMvc(null);

        // 已登入其它租戶的使用者開啟分享（前端帶著自己的租戶頭）：仍按分享記錄的租戶執行
        JSONObject detail = perform(mvc, get(API_PREFIX + "/document").header("Aj-Share-Token", "good-token")
                .header("Authorization", "Bearer login-token").header("tenant-id", OTHER_TENANT_ID));
        assertEquals(0, detail.getIntValue("code"), detail.toJSONString());
        assertEquals(Collections.singletonList(SHARE_TENANT_ID), tenantIdsInGate);

        // 登入使用者帶著第三個租戶的請求頭：宿主照常拒絕越權，不進入分享介面
        JSONObject forbidden = perform(mvc, get(API_PREFIX + "/document").header("Aj-Share-Token", "good-token")
                .header("Authorization", "Bearer login-token").header("tenant-id", 3L));
        assertEquals(FORBIDDEN.getCode().intValue(), forbidden.getIntValue("code"), forbidden.toJSONString());
        assertEquals(Collections.singletonList(SHARE_TENANT_ID), tenantIdsInGate);
    }

    @Test
    public void testHttp_dashboardDataPage_anonymousInShareTenant() throws Exception {
        // mock 方法：分享屬於 SHARE_TENANT_ID；分頁取數記錄所在的租戶，返回當頁 1 行、總數 21
        when(shareAccessService.getTenantIdByAccessToken("good-token")).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.getDashboardDataPage(eq("good-token"), any())).thenAnswer(invocation -> {
            tenantIdsInGate.add(TenantContextHolder.getTenantId());
            AjDashboardGetDataReqVO reqVO = invocation.getArgument(1);
            assertEquals("widget-table", reqVO.getChartType());
            assertEquals("s1", reqVO.getSetCode());
            assertEquals(3, reqVO.getContextData().get("pageNo"));
            return new PageResult<>(Collections.<Map<String, Object>>singletonList(Collections.singletonMap("name", "a")), 21L);
        });
        when(shareAccessService.getTenantIdByAccessToken(isNull())).thenThrow(exception(AJ_SHARE_LINK_INVALID));
        MockMvc mvc = buildMockMvc(null);
        String body = "{\"chartType\":\"widget-table\",\"setCode\":\"s1\",\"contextData\":{\"pageNo\":3,\"pageSize\":10}}";

        // 匿名請求（帶著其它租戶的請求頭）：按分享記錄的租戶取數，返回 {list, total}
        JSONObject result = perform(mvc, post(API_PREFIX + "/dashboard-data-page").header("Aj-Share-Token", "good-token")
                .header("tenant-id", OTHER_TENANT_ID).contentType(MediaType.APPLICATION_JSON).content(body));
        assertEquals(0, result.getIntValue("code"), result.toJSONString());
        assertEquals(21, result.getJSONObject("data").getIntValue("total"));
        assertEquals("a", result.getJSONObject("data").getJSONArray("list").getJSONObject(0).getString("name"));
        assertEquals(Collections.singletonList(SHARE_TENANT_ID), tenantIdsInGate);
        assertNull(TenantContextHolder.getTenantId());

        // 不帶權杖：連結已失效，不取數
        JSONObject invalid = perform(mvc, post(API_PREFIX + "/dashboard-data-page")
                .contentType(MediaType.APPLICATION_JSON).content(body));
        assertEquals(AJ_SHARE_LINK_INVALID.getCode().intValue(), invalid.getIntValue("code"), invalid.toJSONString());
        verify(shareAccessService, times(1)).getDashboardDataPage(any(), any());
    }

    // ========== 資料報表的統一路由：GET /document、POST /document-preview、/document-export、/document-print ==========

    @Test
    public void testDocument_typeAndIdFromValidatedRow() throws Exception {
        // mock 方法：兩個權杖分別對應 Word、PDF 報表的分享；下游按型別返回各自公開的內容
        mockValidDocumentToken("word-token", WORD_ID, "doc", "word");
        mockValidDocumentToken("pdf-token", PDF_ID, "pdf_a", "pdf");
        when(documentService.getDocumentForShare(WORD_ID, "word"))
                .thenReturn(new AjDocumentDesignRespVO().setReportName("銷售報告").setReportType("word"));
        when(documentService.previewDocumentForShare(WORD_ID, "word", "{\"sales\":{\"year\":\"2026\"}}"))
                .thenReturn(new AjDocumentDesignRespVO().setReportName("銷售報告").setReportType("word").setContent("{\"body\":{}}"));
        when(documentService.printDocumentForShare(WORD_ID, "word", null))
                .thenReturn(new AjDocumentExportBO("doc.pdf", new byte[]{3, 4, 5}, "application/pdf"));
        when(documentService.exportDocumentForShare(WORD_ID, "word", null, null))
                .thenReturn(new AjDocumentExportBO("doc.docx", new byte[]{6},
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        when(documentService.previewDocumentForShare(PDF_ID, "pdf", null))
                // 下游物件特意帶上編號、查詢引數、資料集編碼、報表編碼、版本號：匿名響應只能傳出名稱、型別和公開快照
                .thenReturn(new AjDocumentDesignRespVO().setReportName("發票套打").setReportType("pdf")
                        .setId(PDF_ID).setReportId(PDF_ID).setVersion(3)
                        .setReportCode("pdf_a").setContent("{\"publicSnapshot\":1}").setSetParam("{}")
                        .setSetCodes(Collections.singletonList("s1")));

        // Word：下游收到的編號、型別都是驗證權杖時確認的那一行的；詳情只有名稱、型別，預覽多了填好資料的文件
        AjShareDocumentRespVO wordDetail = controller.getDocument("word-token").getData();
        assertEquals("銷售報告", wordDetail.getReportName());
        assertEquals("word", wordDetail.getReportType());
        assertNull(wordDetail.getContent());
        assertNull(wordDetail.getSetParam());
        assertNull(wordDetail.getSetCodes());
        assertNull(wordDetail.getReportCode());
        AjShareDocumentRespVO wordPreview = controller.previewDocument("word-token", exportReq().setExportType(null)).getData();
        assertEquals("{\"body\":{}}", wordPreview.getContent());
        assertNull(wordPreview.getSetParam());
        // 列印：瀏覽器直接開啟（inline）；匯出：附件。請求體可省略，此時查詢引數、匯出型別都以 null 傳給下游
        MockHttpServletResponse printResponse = new MockHttpServletResponse();
        controller.printDocument("word-token", null, printResponse);
        assertArrayEquals(new byte[]{3, 4, 5}, printResponse.getContentAsByteArray());
        assertEquals("application/pdf", printResponse.getContentType());
        assertEquals("inline;filename=" + HttpUtils.encodeUtf8("doc.pdf"), printResponse.getHeader("Content-Disposition"));
        MockHttpServletResponse exportResponse = new MockHttpServletResponse();
        controller.exportDocument("word-token", null, exportResponse);
        assertArrayEquals(new byte[]{6}, exportResponse.getContentAsByteArray());
        assertEquals("attachment;filename=" + HttpUtils.encodeUtf8("doc.docx"), exportResponse.getHeader("Content-Disposition"));
        verify(documentService).exportDocumentForShare(WORD_ID, "word", null, null);
        // PDF：預覽只有名稱、型別和服務層組裝的公開快照
        AjShareDocumentRespVO pdfPreview = controller.previewDocument("pdf-token", null).getData();
        assertEquals(AjShareDocumentRespVO.class, pdfPreview.getClass());
        assertEquals("發票套打", pdfPreview.getReportName());
        assertEquals("pdf", pdfPreview.getReportType());
        assertEquals("{\"publicSnapshot\":1}", pdfPreview.getContent());
        assertNull(pdfPreview.getSetParam());
        assertNull(pdfPreview.getSetCodes());
        assertNull(pdfPreview.getReportCode());

        // 斷言：每次都在分享所屬的租戶下驗證；沒有按別的報表編號、別的型別呼叫過下游
        assertEquals(Arrays.asList(SHARE_TENANT_ID, SHARE_TENANT_ID, SHARE_TENANT_ID, SHARE_TENANT_ID, SHARE_TENANT_ID), tenantIdsInGate);
        verify(documentService, never()).getDocumentForShare(eq(EXCEL_ID), any());
        verify(documentService, never()).previewDocumentForShare(any(), eq("excel"), any());
        verify(documentService, never()).printDocumentForShare(eq(PDF_ID), any(), any());
        verify(shareAccessService, never()).validateAccess(any(), any());
    }

    @Test
    public void testDocument_nonDocumentToken_rejectedBeforeContent() {
        // mock 方法：權杖能定位到租戶，但它是列印範本（或大屏）的分享：按資料報表驗證被拒；按 print 驗證能透過（只用來證明沒有被呼叫）
        when(shareAccessService.getTenantIdByAccessToken("print-token")).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.validateDocumentAccess("print-token")).thenThrow(exception(AJ_SHARE_LINK_INVALID));
        lenient().when(shareAccessService.validateAccess("print-token", "print"))
                .thenReturn(new AjReportDO().setId(PRINT_ID).setCode("tpl").setType("print"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // 呼叫，並斷言異常：四個資料報表介面都被拒絕
        assertServiceException(() -> controller.getDocument("print-token"), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.previewDocument("print-token", exportReq()), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.exportDocument("print-token", exportReq(), response), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.printDocument("print-token", null, response), AJ_SHARE_LINK_INVALID);

        // 斷言：不會退而求其次按別的型別放行；沒有查內容、沒有取數、沒有寫檔案
        verify(shareAccessService, times(4)).validateDocumentAccess("print-token");
        verify(shareAccessService, never()).validateAccess(any(), any());
        verifyNoInteractions(documentService, printService, reportService);
        assertEquals(0, response.getContentAsByteArray().length);
        assertNull(response.getHeader("Content-Disposition"));
    }

    @Test
    public void testHttp_documentRoutes_anonymousBinding() throws Exception {
        // mock 方法：Word 分享的權杖有效；下游返回的物件特意多帶了編號、版本號、審計時間
        mockValidDocumentToken("word-token", WORD_ID, "doc", "word");
        when(documentService.getDocumentForShare(WORD_ID, "word"))
                .thenReturn(new AjDocumentDesignRespVO().setReportName("銷售報告").setReportType("word"));
        AjDocumentDesignRespVO preview = new AjDocumentDesignRespVO().setId(WORD_ID).setReportId(WORD_ID).setVersion(3)
                .setReportName("銷售報告").setReportType("word").setContent("{\"body\":{}}")
                .setCreateTime(LocalDateTime.now()).setUpdateTime(LocalDateTime.now());
        when(documentService.previewDocumentForShare(WORD_ID, "word", "{}")).thenReturn(preview);
        when(documentService.exportDocumentForShare(WORD_ID, "word", "{}", "word"))
                .thenReturn(new AjDocumentExportBO("doc.docx", new byte[]{6},
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        when(documentService.printDocumentForShare(WORD_ID, "word", null))
                .thenReturn(new AjDocumentExportBO("doc.pdf", new byte[]{3, 4, 5}, "application/pdf"));
        MockMvc mvc = buildMockMvc(null);

        // 詳情：不帶登入權杖、租戶頭即可進入
        JSONObject detail = perform(mvc, get(API_PREFIX + "/document").header("Aj-Share-Token", "word-token"));
        assertEquals(0, detail.getIntValue("code"), detail.toJSONString());
        assertEquals("word", detail.getJSONObject("data").getString("reportType"));
        assertNull(detail.getJSONObject("data").get("content"));
        // 預覽：請求體裡夾帶的報表編碼、型別、編號一律忽略，下游收到的仍是驗證權杖時確認的那一行；響應只有白名單欄位
        JSONObject previewResult = perform(mvc, post(API_PREFIX + "/document-preview").header("Aj-Share-Token", "word-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"setParam\":\"{}\",\"reportCode\":\"other\",\"reportType\":\"excel\",\"type\":\"pdf\",\"reportId\":99}"));
        assertEquals(0, previewResult.getIntValue("code"), previewResult.toJSONString());
        assertEquals(PUBLIC_KEYS, previewResult.getJSONObject("data").keySet());
        assertEquals("{\"body\":{}}", previewResult.getJSONObject("data").getString("content"));
        verify(documentService).previewDocumentForShare(WORD_ID, "word", "{}");
        // 匯出：附件；匯出型別原樣傳給下游
        MockHttpServletResponse exported = mvc.perform(post(API_PREFIX + "/document-export").header("Aj-Share-Token", "word-token")
                .contentType(MediaType.APPLICATION_JSON).content("{\"setParam\":\"{}\",\"exportType\":\"word\"}")).andReturn().getResponse();
        assertArrayEquals(new byte[]{6}, exported.getContentAsByteArray());
        assertEquals("attachment;filename=" + HttpUtils.encodeUtf8("doc.docx"), exported.getHeader("Content-Disposition"));
        // 列印：沒有請求體也可以，返回瀏覽器直接開啟的 PDF
        MockHttpServletResponse printed = mvc.perform(post(API_PREFIX + "/document-print").header("Aj-Share-Token", "word-token"))
                .andReturn().getResponse();
        assertArrayEquals(new byte[]{3, 4, 5}, printed.getContentAsByteArray());
        assertEquals("application/pdf", printed.getContentType());
        assertEquals("inline;filename=" + HttpUtils.encodeUtf8("doc.pdf"), printed.getHeader("Content-Disposition"));
        assertEquals(Arrays.asList(SHARE_TENANT_ID, SHARE_TENANT_ID, SHARE_TENANT_ID, SHARE_TENANT_ID), tenantIdsInGate);
        assertNull(TenantContextHolder.getTenantId());

        // 按格式分段的舊路由已經沒有了：不是匿名介面，未登入的請求進不來，也不會進入權杖驗證
        for (RequestBuilder request : Arrays.<RequestBuilder>asList(
                get(API_PREFIX + "/excel").header("Aj-Share-Token", "word-token"),
                get(API_PREFIX + "/word").header("Aj-Share-Token", "word-token"),
                get(API_PREFIX + "/pdf").header("Aj-Share-Token", "word-token"),
                post(API_PREFIX + "/excel-preview").header("Aj-Share-Token", "word-token"),
                post(API_PREFIX + "/word-export").header("Aj-Share-Token", "word-token"),
                post(API_PREFIX + "/pdf-export").header("Aj-Share-Token", "word-token"),
                post(API_PREFIX + "/word-print").header("Aj-Share-Token", "word-token"))) {
            JSONObject gone = perform(mvc, request);
            assertEquals(UNAUTHORIZED.getCode().intValue(), gone.getIntValue("code"), gone.toJSONString());
        }
        verify(shareAccessService, times(4)).validateDocumentAccess("word-token");
        verify(shareAccessService, never()).validateAccess(any(), any());
    }

    @Test
    public void testHttp_documentExportType() throws Exception {
        // mock 方法：Excel 分享的權杖有效；沒有請求體、只有查詢引數時下游都按預置返回
        mockValidToken("good-token");
        when(documentService.exportDocumentForShare(EXCEL_ID, "excel", null, null))
                .thenReturn(new AjDocumentExportBO("xls.xlsx", new byte[]{1}, MediaType.APPLICATION_OCTET_STREAM_VALUE));
        when(documentService.exportDocumentForShare(EXCEL_ID, "excel", "{}", "pdf"))
                .thenReturn(new AjDocumentExportBO("xls.pdf", new byte[]{2}, MediaType.APPLICATION_OCTET_STREAM_VALUE));
        MockMvc mvc = buildMockMvc(null);

        // 匯出型別不在 excel、pdf、word 之內：按 @Valid 拒絕，不進入權杖驗證和取數（預覽、列印共用同一個請求物件，同樣拒絕）
        for (String path : Arrays.asList("/document-export", "/document-preview", "/document-print")) {
            JSONObject invalid = perform(mvc, post(API_PREFIX + path).header("Aj-Share-Token", "good-token")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"exportType\":\"xls\"}"));
            assertEquals(BAD_REQUEST.getCode().intValue(), invalid.getIntValue("code"), invalid.toJSONString());
            assertTrue(invalid.getString("msg").contains("匯出型別必須是"), invalid.toJSONString());
        }
        verifyNoInteractions(shareAccessService, documentService);

        // 沒有請求體：查詢引數、匯出型別都以 null 傳給下游（Excel 報表缺匯出型別時由下游的處理類拒絕，這裡只看傳參）
        MockHttpServletResponse noBody = mvc.perform(post(API_PREFIX + "/document-export").header("Aj-Share-Token", "good-token"))
                .andReturn().getResponse();
        assertArrayEquals(new byte[]{1}, noBody.getContentAsByteArray());
        verify(documentService).exportDocumentForShare(EXCEL_ID, "excel", null, null);
        // 合法的匯出型別：原樣傳給下游，與報表型別是兩回事（Excel 報表匯出 PDF）
        MockHttpServletResponse pdf = mvc.perform(post(API_PREFIX + "/document-export").header("Aj-Share-Token", "good-token")
                .contentType(MediaType.APPLICATION_JSON).content("{\"setParam\":\"{}\",\"exportType\":\"pdf\"}")).andReturn().getResponse();
        assertArrayEquals(new byte[]{2}, pdf.getContentAsByteArray());
        assertEquals("attachment;filename=" + HttpUtils.encodeUtf8("xls.pdf"), pdf.getHeader("Content-Disposition"));
        verify(documentService).exportDocumentForShare(EXCEL_ID, "excel", "{}", "pdf");
    }

    // ========== 列印範本：GET /print、POST /print-data ==========

    @Test
    public void testPrint_tokenNotPrintType_rejected() {
        // mock 方法：權杖能定位到租戶，但它是 Excel 分享：按資料報表驗證透過、按 print 驗證被拒
        when(shareAccessService.getTenantIdByAccessToken("excel-token")).thenReturn(SHARE_TENANT_ID);
        lenient().when(shareAccessService.validateDocumentAccess("excel-token"))
                .thenReturn(new AjReportDO().setId(EXCEL_ID).setCode("xls").setType("excel")); // 只用來證明沒有被呼叫
        when(shareAccessService.validateAccess("excel-token", "print")).thenThrow(exception(AJ_SHARE_LINK_INVALID));

        // 呼叫，並斷言異常：兩個列印介面都只認 print 型別的權杖
        assertServiceException(() -> controller.getPrint("excel-token"), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.getPrintData("excel-token", printReq()), AJ_SHARE_LINK_INVALID);
        verify(shareAccessService, times(2)).validateAccess("excel-token", "print");
        verify(shareAccessService, never()).validateDocumentAccess("excel-token"); // 不會退而求其次按別的型別放行

        // 權杖為空、無效：定位租戶時就被拒絕
        when(shareAccessService.getTenantIdByAccessToken(isNull())).thenThrow(exception(AJ_SHARE_LINK_INVALID));
        assertServiceException(() -> controller.getPrint(null), AJ_SHARE_LINK_INVALID);
        assertServiceException(() -> controller.getPrintData(null, null), AJ_SHARE_LINK_INVALID);

        // 斷言：沒有讀取範本，也沒有取數
        verifyNoInteractions(printService, documentService, reportService);
    }

    @Test
    public void testGetPrint_validToken() {
        // mock 方法：權杖有效，範本關聯了資料集
        mockValidPrintToken("print-token");
        when(printService.getPrintForShare(PRINT_ID)).thenReturn(savedPrint("order_list"));

        // 呼叫
        AjSharePrintRespVO resp = controller.getPrint("print-token").getData();

        // 斷言：範本編號只取自驗證權杖時確認的報表；返回名稱、固定型別 print、版式內容和是否關聯資料集，不含資料集編碼、編號、備註
        assertEquals("發貨單", resp.getReportName());
        assertEquals("print", resp.getReportType());
        assertEquals("{\"paper\":{},\"template\":{}}", resp.getContent());
        assertTrue(resp.isDataSetBound());
        assertEquals(Collections.singletonList(SHARE_TENANT_ID), tenantIdsInGate);
        verify(shareAccessService).validateAccess("print-token", "print");

        // 沒有關聯資料集（空、空白）：dataSetBound 為 false
        when(printService.getPrintForShare(PRINT_ID)).thenReturn(savedPrint(null));
        assertFalse(controller.getPrint("print-token").getData().isDataSetBound());
        when(printService.getPrintForShare(PRINT_ID)).thenReturn(savedPrint(" "));
        assertFalse(controller.getPrint("print-token").getData().isDataSetBound());
        // 範本讀不到（已被刪除等）：返回空
        when(printService.getPrintForShare(PRINT_ID)).thenReturn(null);
        assertNull(controller.getPrint("print-token").getData());
    }

    @Test
    public void testGetPrintData_validToken() {
        // mock 方法：權杖有效，取數返回兩行
        mockValidPrintToken("print-token");
        List<JSONObject> rows = Arrays.asList(new JSONObject().fluentPut("orderNo", "SO001"),
                new JSONObject().fluentPut("orderNo", "SO002"));
        when(printService.getPrintDataForShare(PRINT_ID, "{\"order_list\":{\"orderNo\":\"SO001\"}}")).thenReturn(rows);
        when(printService.getPrintDataForShare(PRINT_ID, null)).thenReturn(Collections.<JSONObject>emptyList());

        // 呼叫：帶查詢引數；請求體可省略
        AjSharePrintReqVO reqVO = printReq();
        assertSame(rows, controller.getPrintData("print-token", reqVO).getData());
        assertTrue(controller.getPrintData("print-token", null).getData().isEmpty());

        // 斷言：範本編號只取自驗證權杖時確認的報表，在分享所屬的租戶下執行
        assertEquals(Arrays.asList(SHARE_TENANT_ID, SHARE_TENANT_ID), tenantIdsInGate);
        verify(printService, never()).getPrintDataForShare(eq(99L), any());
    }

    @Test
    public void testHttp_printAnonymous() throws Exception {
        // mock 方法：權杖有效、範本關聯了資料集；非 print 權杖被拒
        mockValidPrintToken("print-token");
        when(printService.getPrintForShare(PRINT_ID)).thenReturn(savedPrint("order_list"));
        when(printService.getPrintDataForShare(PRINT_ID, "{\"order_list\":{\"orderNo\":\"SO001\"}}"))
                .thenReturn(Collections.singletonList(new JSONObject().fluentPut("orderNo", "SO001")));
        when(shareAccessService.getTenantIdByAccessToken("excel-token")).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.validateAccess("excel-token", "print")).thenThrow(exception(AJ_SHARE_LINK_INVALID));
        MockMvc mvc = buildMockMvc(null);

        // 不帶登入權杖、租戶頭：列印介面放行，響應只有公開欄位（沒有資料集編碼、編號、版本號、備註）
        JSONObject detail = perform(mvc, get(API_PREFIX + "/print").header("Aj-Share-Token", "print-token"));
        assertEquals(0, detail.getIntValue("code"), detail.toJSONString());
        assertEquals(new HashSet<>(Arrays.asList("reportName", "reportType", "content", "dataSetBound")),
                detail.getJSONObject("data").keySet());
        assertEquals("print", detail.getJSONObject("data").getString("reportType"));
        assertTrue(detail.getJSONObject("data").getBooleanValue("dataSetBound"));
        // 取數：按分享所屬的租戶（帶著其它租戶的請求頭也一樣），返回行列表
        JSONObject data = perform(mvc, post(API_PREFIX + "/print-data").header("Aj-Share-Token", "print-token")
                .header("tenant-id", OTHER_TENANT_ID).contentType(MediaType.APPLICATION_JSON)
                .content("{\"setParam\":\"{\\\"order_list\\\":{\\\"orderNo\\\":\\\"SO001\\\"}}\"}"));
        assertEquals(0, data.getIntValue("code"), data.toJSONString());
        assertEquals("SO001", data.getJSONArray("data").getJSONObject(0).getString("orderNo"));
        assertEquals(Arrays.asList(SHARE_TENANT_ID, SHARE_TENANT_ID), tenantIdsInGate);
        assertNull(TenantContextHolder.getTenantId());

        // 權杖型別不是 print：連結已失效，不讀範本
        JSONObject wrongType = perform(mvc, get(API_PREFIX + "/print").header("Aj-Share-Token", "excel-token"));
        assertEquals(AJ_SHARE_LINK_INVALID.getCode().intValue(), wrongType.getIntValue("code"), wrongType.toJSONString());
        JSONObject wrongTypeData = perform(mvc, post(API_PREFIX + "/print-data").header("Aj-Share-Token", "excel-token")
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertEquals(AJ_SHARE_LINK_INVALID.getCode().intValue(), wrongTypeData.getIntValue("code"), wrongTypeData.toJSONString());
        verify(printService, times(1)).getPrintForShare(any());
        verify(printService, times(1)).getPrintDataForShare(any(), any());

        // 查詢引數超長：按 @Valid 拒絕，不進入權杖驗證和取數
        JSONObject tooLong = perform(mvc, post(API_PREFIX + "/print-data").header("Aj-Share-Token", "print-token")
                .contentType(MediaType.APPLICATION_JSON).content("{\"setParam\":\"" + StrUtil.repeat('a', 8193) + "\"}"));
        assertEquals(BAD_REQUEST.getCode().intValue(), tooLong.getIntValue("code"), tooLong.toJSONString());
        assertTrue(tooLong.getString("msg").contains("查詢引數長度不能超過 8192"), tooLong.toJSONString());
        verify(printService, times(1)).getPrintDataForShare(any(), any());
    }

    // ========== 輔助 ==========

    private static AjSharePrintReqVO printReq() {
        AjSharePrintReqVO reqVO = new AjSharePrintReqVO();
        reqVO.setSetParam("{\"order_list\":{\"orderNo\":\"SO001\"}}");
        return reqVO;
    }

    private static AjShareDocumentReqVO exportReq() {
        AjShareDocumentReqVO reqVO = new AjShareDocumentReqVO();
        reqVO.setSetParam("{\"sales\":{\"year\":\"2026\"}}");
        reqVO.setExportType("excel");
        return reqVO;
    }

    /**
     * 權杖有效：對應報表 xls 的 Excel 分享，屬於 SHARE_TENANT_ID，並記錄驗證時所在的租戶
     */
    private void mockValidToken(String token) {
        mockValidDocumentToken(token, EXCEL_ID, "xls", "excel");
    }

    /**
     * 權杖有效：對應一張資料報表（Excel、Word、PDF）的分享，屬於 SHARE_TENANT_ID，並記錄驗證時所在的租戶
     */
    private void mockValidDocumentToken(String token, Long reportId, String reportCode, String reportType) {
        when(shareAccessService.getTenantIdByAccessToken(token)).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.validateDocumentAccess(token)).thenAnswer(invocation -> {
            tenantIdsInGate.add(TenantContextHolder.getTenantId());
            return new AjReportDO().setId(reportId).setCode(reportCode).setType(reportType);
        });
    }

    /**
     * 已儲存的 Excel 的匿名詳情。這裡特意多帶了編號、版本號、審計時間（真實的處理類不會給）：證明即使下游多給了，匿名響應裡也沒有
     */
    private void mockSavedExcel() {
        AjDocumentDesignRespVO excel = new AjDocumentDesignRespVO().setId(EXCEL_ID).setReportId(EXCEL_ID)
                .setReportCode("xls").setReportName("銷售報表").setReportType("excel")
                .setSetCodes(Collections.singletonList("sales")).setSetParam("{}").setContent("[]").setVersion(3)
                .setCreateTime(LocalDateTime.now()).setUpdateTime(LocalDateTime.now());
        when(documentService.getDocumentForShare(EXCEL_ID, "excel")).thenReturn(excel);
    }

    /**
     * 權杖有效：對應報表 tpl 的列印範本分享，屬於 SHARE_TENANT_ID，並記錄驗證時所在的租戶
     */
    private void mockValidPrintToken(String token) {
        when(shareAccessService.getTenantIdByAccessToken(token)).thenReturn(SHARE_TENANT_ID);
        when(shareAccessService.validateAccess(token, "print")).thenAnswer(invocation -> {
            tenantIdsInGate.add(TenantContextHolder.getTenantId());
            return new AjReportDO().setId(PRINT_ID).setCode("tpl").setType("print");
        });
    }

    private static AjPrintRespVO savedPrint(String setCode) {
        AjPrintRespVO print = new AjPrintRespVO();
        print.setId(7L);
        print.setCode("tpl");
        print.setName("發貨單");
        print.setContent("{\"paper\":{},\"template\":{}}");
        print.setSetCode(setCode);
        print.setRemark("內部備註");
        print.setVersion(4);
        print.setCreateTime(LocalDateTime.now());
        print.setUpdateTime(LocalDateTime.now());
        return print;
    }

    /**
     * 共用的預覽結果：管理端的 Response VO，帶編號、版本號、審計時間
     */
    private static AjDocumentDesignRespVO adminPreview() {
        AjDocumentDesignRespVO preview = new AjDocumentDesignRespVO();
        preview.setId(1L);
        preview.setReportId(1L);
        preview.setReportCode("xls");
        preview.setReportName("銷售報表");
        preview.setReportType("excel");
        preview.setSetCodes(Collections.singletonList("sales"));
        preview.setSetParam("{\"sales\":{}}");
        preview.setContent("[{\"name\":\"展開後\"}]");
        preview.setVersion(3);
        preview.setCreateTime(LocalDateTime.now());
        preview.setUpdateTime(LocalDateTime.now());
        return preview;
    }

    private static JSONObject perform(MockMvc mvc, RequestBuilder request) throws Exception {
        String body = mvc.perform(request).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.parseObject(body);
    }

    /**
     * 掛載匿名介面、管理端分享介面，以及宿主的租戶上下文、Spring Security、租戶驗證三個過濾器（同執行時的先後順序）
     *
     * @param tokenHeader 配置的訪問權杖請求頭名；為空時不配置，走預設值
     */
    private MockMvc buildMockMvc(String tokenHeader) {
        GenericWebApplicationContext context = new GenericWebApplicationContext(new MockServletContext());
        if (tokenHeader != null) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                    Collections.<String, Object>singletonMap(AjReportProperties.PREFIX + ".share.token-header", tokenHeader)));
        }
        AnnotationConfigUtils.registerAnnotationConfigProcessors(context);
        WebProperties webProperties = new WebProperties();
        new WebFrameworkUtils(webProperties); // 登入過濾器按地址字首取使用者型別
        SecurityProperties securityProperties = new SecurityProperties();
        GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler("test", mock(ApiErrorLogCommonApi.class));
        context.registerBean(WebProperties.class, () -> webProperties);
        context.registerBean(SecurityProperties.class, () -> securityProperties);
        context.registerBean(GlobalExceptionHandler.class, () -> globalExceptionHandler);
        context.registerBean(AuthenticationEntryPointImpl.class);
        context.registerBean(AccessDeniedHandlerImpl.class);
        context.registerBean(TokenAuthenticationFilter.class, () -> new TokenAuthenticationFilter(securityProperties,
                globalExceptionHandler, oauth2TokenApi));
        context.registerBean(SecurityConfiguration.class); // 本模組的 AuthorizeRequestsCustomizer
        context.registerBean(WebMvcConfig.class);
        context.registerBean(WebSecurityConfig.class);
        context.registerBean(YudaoWebSecurityConfigurerAdapter.class);
        context.getBeanFactory().registerSingleton("ajShareAccessController", controller);
        context.getBeanFactory().registerSingleton("ajShareController", new AjShareController());
        context.refresh();
        contexts.add(context);
        // 租戶驗證過濾器：忽略租戶的地址由宿主按 @TenantIgnore 收集
        YudaoTenantAutoConfiguration tenantConfiguration = new YudaoTenantAutoConfiguration();
        context.getAutowireCapableBeanFactory().autowireBean(tenantConfiguration);
        Filter tenantSecurityFilter = tenantConfiguration.tenantSecurityWebFilter(new TenantProperties(), webProperties,
                globalExceptionHandler, mock(TenantFrameworkService.class)).getFilter();
        return MockMvcBuilders.webAppContextSetup(context)
                .addFilters(new TenantContextWebFilter(), context.getBean("springSecurityFilterChain", Filter.class),
                        tenantSecurityFilter)
                .build();
    }

    /**
     * Spring MVC：請求對映用宿主的 /admin-api 字首規則（YudaoWebAutoConfiguration#webMvcRegistrations）
     */
    @Configuration
    static class WebMvcConfig extends DelegatingWebMvcConfiguration {

        @Override
        protected RequestMappingHandlerMapping createRequestMappingHandlerMapping() {
            return new YudaoWebAutoConfiguration().webMvcRegistrations(new WebProperties()).getRequestMappingHandlerMapping();
        }

    }

    @Configuration
    @EnableWebSecurity
    static class WebSecurityConfig {
    }

}
