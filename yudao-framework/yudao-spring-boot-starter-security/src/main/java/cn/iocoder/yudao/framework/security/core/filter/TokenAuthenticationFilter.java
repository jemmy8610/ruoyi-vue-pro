package cn.iocoder.yudao.framework.security.core.filter;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCheckRespDTO;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.security.config.SecurityProperties;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.web.core.handler.GlobalExceptionHandler;
import cn.iocoder.yudao.framework.web.core.util.WebFrameworkUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Token 過濾器，驗證 token 的有效性
 * 驗證透過後，獲得 {@link LoginUser} 資訊，並加入到 Spring Security 上下文
 *
 * @author 芋道原始碼
 */
@RequiredArgsConstructor
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private final SecurityProperties securityProperties;

    private final GlobalExceptionHandler globalExceptionHandler;

    private final OAuth2TokenCommonApi oauth2TokenApi;

    @Override
    @SuppressWarnings("NullableProblems")
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = SecurityFrameworkUtils.obtainAuthorization(request,
                securityProperties.getTokenHeader(), securityProperties.getTokenParameter());
        if (StrUtil.isNotEmpty(token)) {
            Integer userType = WebFrameworkUtils.getLoginUserType(request);
            try {
                // 1.1 基於 token 構建登入使用者
                LoginUser loginUser = buildLoginUserByToken(token, userType);
                // 1.2 模擬 Login 功能，方便日常開發除錯
                if (loginUser == null) {
                    loginUser = mockLoginUser(request, token, userType);
                }

                // 2. 設定目前使用者
                if (loginUser != null) {
                    SecurityFrameworkUtils.setLoginUser(loginUser, request);
                }
            } catch (Throwable ex) {
                CommonResult<?> result = globalExceptionHandler.allExceptionHandler(request, ex);
                ServletUtils.writeJSON(response, result);
                return;
            }
        }

        // 繼續過濾鏈
        chain.doFilter(request, response);
    }

    /**
     * 基於訪問權杖構建登入使用者
     *
     * 權杖不存在或驗證不透過時返回 null，由後續的模擬登入或匿名訪問處理。
     * 請求帶有使用者型別時，權杖的使用者型別必須一致，否則丟擲 AccessDeniedException。
     *
     * @param token 訪問權杖
     * @param userType 請求路徑對應的使用者型別，WebSocket 等路徑為 null
     * @return 登入使用者
     */
    private LoginUser buildLoginUserByToken(String token, Integer userType) {
        try {
            OAuth2AccessTokenCheckRespDTO accessToken = oauth2TokenApi.checkAccessToken(token);
            if (accessToken == null) {
                return null;
            }
            // 使用者型別不匹配，無許可權
            // 注意：只有 /admin-api/* 和 /app-api/* 有 userType，才需要比對使用者型別
            // 類似 WebSocket 的 /ws/* 連線地址，是不需要比對使用者型別的
            if (userType != null
                    && ObjUtil.notEqual(accessToken.getUserType(), userType)) {
                throw new AccessDeniedException("錯誤的使用者型別");
            }
            // 構建登入使用者
            return new LoginUser().setId(accessToken.getUserId()).setUserType(accessToken.getUserType())
                    .setInfo(accessToken.getUserInfo()) // 額外的使用者資訊
                    .setTenantId(accessToken.getTenantId()).setScopes(accessToken.getScopes())
                    .setExpiresTime(accessToken.getExpiresTime());
        } catch (ServiceException serviceException) {
            // 驗證 Token 不透過時，考慮到一些介面是無需登入的，所以直接返回 null 即可
            return null;
        }
    }

    /**
     * 模擬登入使用者，方便日常開發除錯
     *
     * 注意，線上上環境下，一定要關閉該功能！！！
     *
     * @param request 請求
     * @param token 模擬的 token，格式為 {@link SecurityProperties#getMockSecret()} + 使用者編號
     * @param userType 使用者型別
     * @return 模擬的 LoginUser
     */
    private LoginUser mockLoginUser(HttpServletRequest request, String token, Integer userType) {
        if (!securityProperties.getMockEnable()) {
            return null;
        }
        // 必須以 mockSecret 開頭
        if (!token.startsWith(securityProperties.getMockSecret())) {
            return null;
        }
        // 構建模擬使用者
        Long userId = Long.valueOf(token.substring(securityProperties.getMockSecret().length()));
        return new LoginUser().setId(userId).setUserType(userType)
                .setTenantId(WebFrameworkUtils.getTenantId(request));
    }

}
