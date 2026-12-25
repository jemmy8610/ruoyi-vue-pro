package cn.iocoder.yudao.framework.tenant.core.security;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.framework.web.config.WebProperties;
import cn.iocoder.yudao.framework.web.core.filter.ApiRequestFilter;
import cn.iocoder.yudao.framework.web.core.handler.GlobalExceptionHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.AntPathMatcher;

import java.io.IOException;
import java.util.Set;

/**
 * 多租戶 Security Web 過濾器
 * 1. 如果是登陸的使用者，驗證是否有許可權訪問該租戶，避免越權問題。
 * 2. 如果請求未帶租戶的編號，檢查是否是忽略的 URL，否則也不允許訪問。
 * 3. 驗證租戶是合法，例如說被禁用、到期
 *
 * @author 芋道原始碼
 */
@Slf4j
public class TenantSecurityWebFilter extends ApiRequestFilter {

    private final TenantProperties tenantProperties;

    /**
     * 允許忽略租戶的 URL 列表
     *
     * 目的：解決 <a href="https://gitee.com/zhijiantianya/yudao-cloud/issues/ICUQL9">修改配置會導致 @TenantIgnore Controller 介面過濾失效</>
     */
    private final Set<String> ignoreUrls;

    private final AntPathMatcher pathMatcher;

    private final GlobalExceptionHandler globalExceptionHandler;
    private final TenantFrameworkService tenantFrameworkService;

    public TenantSecurityWebFilter(WebProperties webProperties,
                                   TenantProperties tenantProperties,
                                   Set<String> ignoreUrls,
                                   GlobalExceptionHandler globalExceptionHandler,
                                   TenantFrameworkService tenantFrameworkService) {
        super(webProperties);
        this.tenantProperties = tenantProperties;
        this.ignoreUrls = ignoreUrls;
        this.pathMatcher = new AntPathMatcher();
        this.globalExceptionHandler = globalExceptionHandler;
        this.tenantFrameworkService = tenantFrameworkService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Long tenantId = TenantContextHolder.getTenantId();
        // 1. 登陸的使用者，驗證是否有許可權訪問該租戶，避免越權問題。
        LoginUser user = SecurityFrameworkUtils.getLoginUser();
        if (user != null) {
            // 如果取得不到租戶編號，則嘗試使用登陸使用者的租戶編號
            if (tenantId == null) {
                tenantId = user.getTenantId();
                TenantContextHolder.setTenantId(tenantId);
            // 如果傳遞了租戶編號，則進行比對租戶編號，避免越權問題
            } else if (ObjUtil.notEqual(user.getTenantId(), TenantContextHolder.getTenantId())) {
                log.error("[doFilterInternal][租戶({}) User({}/{}) 越權訪問租戶({}) URL({}/{})]",
                        user.getTenantId(), user.getId(), user.getUserType(),
                        TenantContextHolder.getTenantId(), request.getRequestURI(), request.getMethod());
                ServletUtils.writeJSON(response, CommonResult.error(GlobalErrorCodeConstants.FORBIDDEN.getCode(),
                        "您無權存取該租戶的資料"));
                return;
            }
        }

        // 如果非允許忽略租戶的 URL，則驗證租戶是否合法
        if (!isIgnoreUrl(request)) {
            // 2. 如果請求未帶租戶的編號，不允許訪問。
            if (tenantId == null) {
                log.error("[doFilterInternal][URL({}/{}) 未傳遞租戶編號]", request.getRequestURI(), request.getMethod());
                ServletUtils.writeJSON(response, CommonResult.error(GlobalErrorCodeConstants.BAD_REQUEST.getCode(),
                        "請求的租戶標識未傳遞，請進行排查"));
                return;
            }
            // 3. 驗證租戶是合法，例如說被禁用、到期
            try {
                tenantFrameworkService.validTenant(tenantId);
            } catch (Throwable ex) {
                CommonResult<?> result = globalExceptionHandler.allExceptionHandler(request, ex);
                ServletUtils.writeJSON(response, result);
                return;
            }
        } else { // 如果是允許忽略租戶的 URL，若未傳遞租戶編號，則預設忽略租戶編號，避免報錯
            if (tenantId == null) {
                TenantContextHolder.setIgnore(true);
            }
        }

        // 繼續過濾
        chain.doFilter(request, response);
    }

    /**
     * 判斷請求是否允許忽略租戶
     *
     * 去掉 context-path 後，先按完整路徑快速匹配，再逐個按 Ant 路徑匹配。
     * 同時檢查設定項 yudao.tenant.ignore-urls 和 @TenantIgnore 介面收集到的 URL。
     */
    private boolean isIgnoreUrl(HttpServletRequest request) {
        String apiUri = request.getRequestURI().substring(request.getContextPath().length());
        // 快速匹配，保證效能
        if (CollUtil.contains(tenantProperties.getIgnoreUrls(), apiUri)
            || CollUtil.contains(ignoreUrls, apiUri)) {
            return true;
        }
        // 逐個 Ant 路徑匹配
        for (String url : tenantProperties.getIgnoreUrls()) {
            if (pathMatcher.match(url, apiUri)) {
                return true;
            }
        }
        for (String url : ignoreUrls) {
            if (pathMatcher.match(url, apiUri)) {
                return true;
            }
        }
        return false;
    }

}
