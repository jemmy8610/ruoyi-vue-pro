package cn.iocoder.yudao.module.report.framework.jmreport.core.service;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCheckRespDTO;
import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.security.config.SecurityProperties;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.jeecg.modules.jmreport.api.JmReportTokenServiceI;
import org.springframework.http.HttpHeaders;

/**
 * {@link JmReportTokenServiceI} 實現類，提供積木報表的 Token 驗證、使用者資訊的查詢等功能
 *
 * @author 隨心
 */
@RequiredArgsConstructor
public class JmReportTokenServiceImpl implements JmReportTokenServiceI {

    /**
     * 積木 token head 頭
     */
    private static final String JM_TOKEN_HEADER = "X-Access-Token";
    /**
     * auth 相關格式
     */
    private static final String AUTHORIZATION_FORMAT = SecurityFrameworkUtils.AUTHORIZATION_BEARER + " %s";
    /**
     * 超級管理員在積木報表（儀表盤/大屏設計器、報表設計器）的所有許可權指令
     *
     * 使用時，需要返回副本，避免積木修改該陣列
     */
    private static final String[] SUPER_ADMIN_PERMISSIONS = new String[]{
            // ========== 第一塊：大屏（儀表盤 BI）按鈕許可權 ==========
            "drag:datasource:testConnection",       // 資料來源連線測試
            "drag:datasource:saveOrUpate",          // 資料來源新增/編輯
            "drag:datasource:delete",               // 資料來源刪除
            "drag:datasource:deleteBatch",          // 資料來源批次刪除
            "drag:datasource:queryById",            // 資料來源詳情查詢
            "drag:dataset:save",                    // 資料集儲存
            "drag:dataset:delete",                  // 資料集刪除
            "drag:analysis:sql",                    // SQL解析
            "drag:design:getTotalData",             // 儀表盤對Online表單展示資料
            "drag:iconlib:config",                  // 圖示庫配置
            "onl:drag:clear:recovery",              // 清空回收站
            "onl:drag:page:delete",                 // 儀表盤頁面刪除
            "onl:drag:category:delete",             // 儀表盤分類刪除
            "onl:drag:comp:add",                    // 元件新增
            "onl:drag:comp:edit",                   // 元件編輯
            "onl:drag:comp:delete",                 // 元件刪除
            "onl:drag:comp:deleteBatch",            // 元件批次刪除
            "onl:drag:getRawTableData",             // 取得原始表資料
            // ========== 第二塊：積木報表按鈕許可權 ==========
            "jmreport:exportJob:plugin",            // 匯出任務-外掛
            "jmreport:exportJob:list",              // 匯出任務-列表
            "jmreport:exportJob:save",              // 匯出任務-儲存
            "jmreport:exportJob:detail",            // 匯出任務-詳情
            "jmreport:exportJob:delete",            // 匯出任務-刪除
            "jmreport:exportJob:status",            // 匯出任務-狀態變更
            "jmreport:exportJob:run",               // 匯出任務-執行
            "jmreport:exportJob:export",            // 匯出任務-匯出
            "jmreport:map:add",                     // 地圖-新增
            "jmreport:map:delete",                  // 地圖-刪除
            "jmreport:reportGroup:list",            // 報表分組-列表
            "jmreport:reportGroup:detail",          // 報表分組-詳情
            "jmreport:reportGroup:save",            // 報表分組-儲存
            "jmreport:reportGroup:delete",          // 報表分組-刪除
            "jmreport:category:add",                // 報表分類-新增
            "jmreport:category:edit",               // 報表分類-編輯
            "jmreport:category:delete",             // 報表分類-刪除
            "jmreport:category:reduction",          // 報表分類-還原
            "jmreport:category:completelyDelete",   // 報表分類-徹底刪除
            "jmreport:category:batchMove",          // 報表分類-批次移動
            "jmreport:category:folderSort",         // 報表分類-資料夾排序
            "jmreport:datasource:testConnection",   // 資料來源-連線測試
            "jmreport:datasource:saveOrUpate",      // 資料來源-新增/編輯
            "jmreport:datasource:delete",           // 資料來源-刪除
            "jmreport:datasource:query",            // 資料來源-查詢(列表/詳情)
            "jmreport:design:loadTableData",        // 設計器-載入表資料
            "jmreport:design:parseField",           // 設計器-解析欄位(SQL/API/JavaBean/填報處理器)
            "jmreport:design:loadTable",            // 設計器-庫表/欄位後設資料查詢
            "jmreport:design:saveDb",               // 設計器-資料集儲存
            "jmreport:design:filesDataset",         // 設計器-檔案資料集
            "jmreport:design:editEnhance",          // 設計器-增強程式碼(JS/CSS/Python)
            "jmreport:ai:tableMeta",                // AI-表後設資料管理
            "jimu:chat2bi:permEdit"                 // Chat2BI-許可權編輯
    };

    private final OAuth2TokenCommonApi oauth2TokenApi;
    private final PermissionCommonApi permissionApi;

    private final SecurityProperties securityProperties;

    /**
     * 自定義 API 資料集appian自定義 Header，解決 Token 傳遞。
     * 參考 <a href="http://report.jeecg.com/2222224">api資料集token機制詳解</a> 文件
     *
     * 無請求上下文、或者 X-Access-Token 為空白時，返回空的 Header，交給下游按未認證處理
     *
     * @return 新 head
     */
    @Override
    public HttpHeaders customApiHeader() {
        // 讀取積木報表系統的 token
        HttpServletRequest request = ServletUtils.getRequest();
        String token = request != null ? request.getHeader(JM_TOKEN_HEADER) : null;

        // 設定到 yudao 系統的 token
        HttpHeaders headers = new HttpHeaders();
        if (StrUtil.isNotBlank(token)) {
            headers.add(securityProperties.getTokenHeader(), String.format(AUTHORIZATION_FORMAT, token));
        }
        return headers;
    }

    /**
     * 驗證 Token 是否有效，即驗證透過
     *
     * @param token JmReport 前端傳遞的 token
     * @return 是否認證透過
     */
    @Override
    public Boolean verifyToken(String token) {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            return true;
        }
        return buildLoginUserByToken(token) != null;
    }

    /**
     * 獲得使用者編號
     * <p>
     * 雖然方法名獲得的是 username，實際對應到專案中是使用者編號
     *
     * @param token JmReport 前端傳遞的 token
     * @return 使用者編號
     */
    @Override
    public String getUsername(String token) {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            return String.valueOf(userId);
        }
        LoginUser user = buildLoginUserByToken(token);
        return user == null ? null : String.valueOf(user.getId());
    }

    /**
     * 基於 token 構建登入使用者
     *
     * @param token token
     * @return 返回 token 對應的使用者資訊
     */
    private LoginUser buildLoginUserByToken(String token) {
        if (StrUtil.isEmpty(token)) {
            return null;
        }
        // ① 參考 TokenAuthenticationFilter 的認證邏輯（Security 的上下文清理，交給 Spring Security 完成）
        // 目的：實現基於 JmReport 前端傳遞的 token，實現認證
        boolean oldIgnore = TenantContextHolder.isIgnore();
        TenantContextHolder.setIgnore(true); // 忽略租戶，保證可查詢到 token 資訊
        LoginUser user = null;
        try {
            OAuth2AccessTokenCheckRespDTO accessToken = oauth2TokenApi.checkAccessToken(token);
            if (accessToken == null) {
                return null;
            }
            user = new LoginUser().setId(accessToken.getUserId()).setUserType(accessToken.getUserType())
                    .setTenantId(accessToken.getTenantId()).setScopes(accessToken.getScopes());
        } catch (ServiceException ignored) {
            // do nothing：如果報錯，說明認證失敗，則返回 false 即可
        } finally {
            // 恢復進入前的忽略租戶狀態，避免認證失敗、丟擲異常時殘留；認證成功時，下面的 ② 會重新設定
            TenantContextHolder.setIgnore(oldIgnore);
        }
        if (user == null) {
            return null;
        }
        SecurityFrameworkUtils.setLoginUser(user, WebFrameworkUtils.getRequest());

        // ② 參考 TenantContextWebFilter 實現（Tenant 的上下文清理，交給 TenantContextWebFilter 完成）
        // 目的：基於 LoginUser 獲得到的租戶編號，設定到 Tenant 上下文，避免查詢資料庫時的報錯
        TenantContextHolder.setIgnore(false);
        TenantContextHolder.setTenantId(user.getTenantId());
        return user;
    }

    @Override
    public String[] getRoles(String token) {
        // 設定租戶上下文。原因是：/jmreport/** 純前端地址，不會走 buildLoginUserByToken 邏輯
        LoginUser loginUser = getLoginUserAndSetTenant();
        if (loginUser == null) {
            return null;
        }

        // 參見文件 https://help.jeecg.com/jimureport/prodSafe.html 文件
        // 適配：如果是本系統的管理員，則轉換成 jimu 報表的管理員
        return permissionApi.hasAnyRoles(loginUser.getId(), RoleCodeEnum.SUPER_ADMIN.getCode())
                ? new String[]{"admin"} : null;
    }

    @Override
    public String getTenantId() {
        // 補充說明：不能直接透過 TenantContext 取得，因為 jimu 報表前端請求時，沒有帶上 tenant-id Header
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            return null;
        }
        return StrUtil.toStringOrNull(loginUser.getTenantId());
    }

    @Override
    public String[] getPermissions(String token) {
        // 設定租戶上下文
        LoginUser loginUser = getLoginUserAndSetTenant();
        if (loginUser == null) {
            return null;
        }

        // 參見文件 https://help.jimureport.com/prodSafe/ 文件
        // 適配：如果是本系統的管理員，則返回積木報表（儀表盤/大屏設計器、報表設計器）的所有許可權指令
        // 如果不處理，會碰到 https://t.zsxq.com/yzlkA 反饋的問題
        // 許可權清單參考 https://gitee.com/zhijiantianya/ruoyi-vue-pro/pulls/1600
        if (permissionApi.hasAnyRoles(loginUser.getId(), RoleCodeEnum.SUPER_ADMIN.getCode())) {
            return SUPER_ADMIN_PERMISSIONS.clone();
        }
        return null;
    }

    /**
     * 獲得登入使用者，並將它的租戶編號設定到租戶上下文
     *
     * @return 登入使用者；未登入時，返回 null
     */
    private static LoginUser getLoginUserAndSetTenant() {
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser != null) {
            TenantContextHolder.setTenantId(loginUser.getTenantId());
        }
        return loginUser;
    }

}
