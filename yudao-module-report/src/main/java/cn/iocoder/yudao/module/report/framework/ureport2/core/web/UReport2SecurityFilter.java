package cn.iocoder.yudao.module.report.framework.ureport2.core.web;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.web.core.handler.GlobalExceptionHandler;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import cn.iocoder.yudao.module.report.framework.ureport2.core.provider.UReport2DatabaseReportProvider;
import com.bstek.ureport.console.UReportServlet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.UREPORT2_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.UREPORT2_QUERY;

/**
 * UReport2 請求的安全過濾器
 *
 * UReport2 的請求（/ureport/**）不屬於 /admin-api/**，TenantSecurityWebFilter 不會處理它，所以由本過濾器補充：
 * 1. 驗證登入使用者是管理後台使用者，並且擁有 UReport2 許可權：設計許可權可存取全部請求；檢視許可權只能訪問 {@link #QUERY_ACTIONS}，並且只能訪問已儲存的報表
 * 2. 基於已認證的 {@link LoginUser} 設定租戶上下文；如果傳遞了 tenant-id Header 或 tenantId 引數，則必須與登入使用者的租戶一致
 * 3. 驗證租戶是合法，例如說被禁用、到期
 * 4. 透過 {@link UReport2SessionRequestWrapper} 為 UReport2 的 Session 快取提供穩定編號
 * 5. 請求結束時，清理 {@link UReport2ReportDefinitionCache} 記錄在目前執行緒的待寫入版本號，避免執行緒池複用時累積
 *
 * 認證由 TokenAuthenticationFilter 基於 token 引數完成，本過濾器需要在 Spring Security 過濾器之後執行。
 * 靜態資源 {@link #STATIC_RESOURCE_PREFIX} 免登入，不經過本過濾器的驗證
 *
 * @author 芋道原始碼
 */
@Slf4j
@RequiredArgsConstructor
public class UReport2SecurityFilter extends OncePerRequestFilter {

    // DONE @AI：permissionconstants？新建一個類，把這個搞 過去；這樣好維護點；專案裡，或者 cms 模組裡有例子的；已遷移到 PermissionConstants.UREPORT2_DESIGN，參照 IotPermissionConstants 的風格

    /**
     * UReport2 靜態資源的 URL 字首
     */
    public static final String STATIC_RESOURCE_PREFIX = UReportServlet.URL + "/res/ureport-asserts/";

    //  DONE @AI：全域性有這個 header，可以使用的；tenant-id Header 已改為透過 WebFrameworkUtils#getTenantId 讀取（即全域性的 HEADER_TENANT_ID）。
    //  tenantId 是另一個欄位：前端 iframe 地址上的 URL 引數，由 UReport2 自動附加到後續請求，專案中沒有對應的全域性引數常量，所以保留在這裡；不能改成 tenant-id，否則會破壞已確認的 URL 協議
    /**
     * UReport2 透傳的租戶編號 URL 引數，與前端 report/ureport/index.vue 的 iframe 地址一致
     */
    private static final String PARAMETER_TENANT_ID = "tenantId";
    /**
     * UReport2 的報表檔案 URL 引數
     */
    private static final String PARAMETER_FILE = "_u";

    /**
     * 檢視許可權可存取的 UReport2 Action，格式見 {@link #buildActionKey(HttpServletRequest)}
     *
     * 只包含已儲存報表的預覽、列印、匯出，與 preview.bundle.js 的呼叫一致；其它的 Action（例如說 /designer、/datasource、/import 等）、
     * 新增的 Action，都需要設計許可權
     */
    private static final Set<String> QUERY_ACTIONS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            // 預覽、分頁、列印
            "/preview", "/preview/loadData", "/preview/loadPrintPages", "/preview/loadPagePaper",
            // 匯出 Excel
            "/excel", "/excel/paging", "/excel/sheet", "/excel97", "/excel97/paging", "/excel97/sheet",
            // 匯出 PDF、PDF 線上列印
            "/pdf", "/pdf/show", "/pdf/newPaging",
            // 匯出 Word
            "/word",
            // 匯出時，回傳預覽頁的圖表圖片
            "/chart/storeData")));

    private final SecurityFrameworkService securityFrameworkService;
    /**
     * 租戶 Service；關閉多租戶時為 null
     */
    private final TenantFrameworkService tenantFrameworkService;
    private final GlobalExceptionHandler globalExceptionHandler;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI().substring(request.getContextPath().length());
        return uri.startsWith(STATIC_RESOURCE_PREFIX);
    }

    @Override
    @SuppressWarnings("NullableProblems")
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // 1. 驗證登入使用者
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            ServletUtils.writeJSON(response, CommonResult.error(UNAUTHORIZED));
            return;
        }
        if (ObjUtil.notEqual(loginUser.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            log.warn("[doFilterInternal][User({}/{}) 非管理後台使用者，無法訪問 URL({}/{})]", loginUser.getId(),
                    loginUser.getUserType(), request.getRequestURI(), request.getMethod());
            ServletUtils.writeJSON(response, CommonResult.error(FORBIDDEN));
            return;
        }

        // 儲存原租戶上下文，結束後恢復
        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            // 2. 設定租戶上下文
            if (tenantFrameworkService != null
                    && !setTenantContext(request, response, loginUser)) {
                return;
            }

            // 3. 驗證 UReport2 許可權：設計許可權可存取全部請求；檢視許可權只能訪問已儲存報表的預覽、列印、匯出
            boolean hasPermission;
            try {
                hasPermission = securityFrameworkService.hasPermission(UREPORT2_DESIGN)
                        || (isQueryRequest(request) && securityFrameworkService.hasPermission(UREPORT2_QUERY));
            } catch (Throwable ex) {
                // 許可權驗證異常（例如說查詢使用者許可權失敗）時，不放行；只處理許可權驗證本身，後續過濾鏈的異常照常丟擲
                writeExceptionResult(request, response, ex);
                return;
            }
            if (!hasPermission) {
                log.warn("[doFilterInternal][User({}) 沒有 UReport2 許可權({}/{})，無法訪問 URL({}/{})]", loginUser.getId(),
                        UREPORT2_DESIGN, UREPORT2_QUERY, request.getRequestURI(), request.getMethod());
                ServletUtils.writeJSON(response, CommonResult.error(FORBIDDEN));
                return;
            }

            // 4. 繼續過濾：為 UReport2 提供穩定的 Session 編號，原因見 UReport2SessionRequestWrapper 說明
            // DONE @AI：最好有個 identity 生成的方法？已抽取為 UReport2SessionRequestWrapper#buildIdentity
            chain.doFilter(new UReport2SessionRequestWrapper(request, loginUser), response);
        } finally {
            // 清理本次請求的範本快取狀態，包括範本不存在、解析失敗等異常情況
            UReport2ReportDefinitionCache.clearPendingVersions();
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    /**
     * 基於登入使用者，設定租戶上下文
     *
     * @param request 請求
     * @param response 響應
     * @param loginUser 登入使用者
     * @return 是否設定成功；失敗時，已寫入響應
     */
    private boolean setTenantContext(HttpServletRequest request, HttpServletResponse response,
                                     LoginUser loginUser) {
        Long tenantId = loginUser.getTenantId();
        if (tenantId == null) {
            log.error("[setTenantContext][User({}/{}) 未關聯租戶，無法訪問 URL({}/{})]", loginUser.getId(),
                    loginUser.getUserType(), request.getRequestURI(), request.getMethod());
            ServletUtils.writeJSON(response, CommonResult.error(BAD_REQUEST.getCode(), "請求的租戶標識未傳遞，請進行排查"));
            return false;
        }
        // 2.1 tenant-id Header、tenantId 引數由客戶端傳遞，只用於比對，避免越權問題；租戶以登入使用者為準
        Long headerTenantId = WebFrameworkUtils.getTenantId(request);
        String paramTenantId = request.getParameter(PARAMETER_TENANT_ID);
        if ((headerTenantId != null && ObjUtil.notEqual(headerTenantId, tenantId))
                || (StrUtil.isNotEmpty(paramTenantId) && ObjUtil.notEqual(paramTenantId, String.valueOf(tenantId)))) {
            log.error("[setTenantContext][租戶({}) User({}/{}) 越權訪問租戶({}/{}) URL({}/{})]", tenantId,
                    loginUser.getId(), loginUser.getUserType(), headerTenantId, paramTenantId,
                    request.getRequestURI(), request.getMethod());
            ServletUtils.writeJSON(response, CommonResult.error(FORBIDDEN.getCode(), "您無權存取該租戶的資料"));
            return false;
        }
        // 2.2 設定租戶上下文
        TenantContextHolder.setTenantId(tenantId);
        TenantContextHolder.setIgnore(false);

        // 2.3 驗證租戶是合法，例如說被禁用、到期
        try {
            tenantFrameworkService.validTenant(tenantId);
        } catch (Throwable ex) {
            writeExceptionResult(request, response, ex);
            return false;
        }
        return true;
    }

    /**
     * 處理異常，並寫入響應
     *
     * 異常日誌使用 {@link UReport2ErrorLogRequestWrapper}，不記錄 token、範本內容等請求引數及請求體
     *
     * @param request 請求
     * @param response 響應
     * @param ex 異常
     */
    private void writeExceptionResult(HttpServletRequest request, HttpServletResponse response, Throwable ex) {
        CommonResult<?> result = globalExceptionHandler.allExceptionHandler(new UReport2ErrorLogRequestWrapper(request), ex);
        ServletUtils.writeJSON(response, result);
    }

    /**
     * 判斷是否為檢視許可權可存取的請求：{@link #QUERY_ACTIONS} 中的 Action，並且只訪問已儲存的報表
     *
     * @param request 請求
     * @return 是否可存取
     */
    private static boolean isQueryRequest(HttpServletRequest request) {
        String actionKey = buildActionKey(request);
        return actionKey != null && QUERY_ACTIONS.contains(actionKey)
                && isSavedReport(request.getParameter(PARAMETER_FILE));
    }

    /**
     * 按 UReportServlet 的分發規則，解析請求對應的 Action 與方法
     *
     * 1. 使用未解碼的 requestURI 去掉 contextPath + /ureport 字首，第一段為 Action 路徑，剩餘部分 trim 後為方法名，與 UReportServlet、BaseServletAction#retriveMethod 一致
     * 2. 方法名為空時，返回 Action 路徑，對應 Action 的預設處理；否則，返回 Action 路徑 + / + 方法名
     *
     * 編碼、大小寫、路徑引數不同的請求，解析結果與 {@link #QUERY_ACTIONS} 不會精確匹配，需要設計許可權
     *
     * @param request 請求
     * @return Action 與方法；不是 UReport2 請求時，返回 null
     */
    private static String buildActionKey(HttpServletRequest request) {
        String path = request.getContextPath() + UReportServlet.URL;
        String uri = request.getRequestURI();
        if (!uri.startsWith(path)) {
            return null;
        }
        String targetUrl = uri.substring(path.length());
        int slashPos = targetUrl.indexOf("/", 1);
        if (slashPos < 0) {
            return targetUrl;
        }
        String action = targetUrl.substring(0, slashPos);
        String method = targetUrl.substring(slashPos + 1).trim();
        return method.isEmpty() ? action : action + "/" + method;
    }

    /**
     * 判斷 _u 引數是否為已儲存的報表，即 {@link UReport2DatabaseReportProvider#PREFIX} 開頭，區分大小寫
     *
     * UReport2 的 Action 使用 URL 解碼兩次後的值載入報表（舊版本的 /pdf/newPaging 使用原值）；
     * 字首不包含 % 和 +，URL 解碼不會改變字首，所以兩種方式都只會從 {@link UReport2DatabaseReportProvider} 載入。
     * 設計器中未儲存的報表（_u=p）、其它的報表來源，都不允許訪問
     *
     * @param file _u 引數
     * @return 是否為已儲存的報表
     */
    private static boolean isSavedReport(String file) {
        return StrUtil.startWith(file, UReport2DatabaseReportProvider.PREFIX);
    }

}
