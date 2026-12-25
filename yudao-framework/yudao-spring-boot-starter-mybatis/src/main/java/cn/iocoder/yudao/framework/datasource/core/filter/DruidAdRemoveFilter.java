package cn.iocoder.yudao.framework.datasource.core.filter;

import com.alibaba.druid.util.Utils;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Druid 底部廣告過濾器
 *
 * @author 芋道原始碼
 */
public class DruidAdRemoveFilter extends OncePerRequestFilter {

    /**
     * common.js 的路徑
     */
    private static final String COMMON_JS_ILE_PATH = "support/http/resources/js/common.js";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, response);
        // 重設緩衝區，響應頭不會被重設
        response.resetBuffer();
        // 取得 common.js
        String text = Utils.readFromResource(COMMON_JS_ILE_PATH);
        // 正則替換 banner, 除去底部的廣告資訊
        text = text.replaceAll("<a.*?banner\"></a><br/>", "");
        text = text.replaceAll("powered.*?shrek.wang</a>", "");
        response.getWriter().write(text);
    }

}
