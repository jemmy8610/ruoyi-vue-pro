package cn.iocoder.yudao.framework.common.enums;

/**
 * Web 過濾器順序的列舉類，保證過濾器按照符合我們的預期
 *
 *  考慮到每個 starter 都需要用到該工具類，所以放到 common 模組下的 enums 包下
 *
 * @author 芋道原始碼
 */
public interface WebFilterOrderEnum {

    int CORS_FILTER = Integer.MIN_VALUE;

    int TRACE_FILTER = CORS_FILTER + 1;

    int REQUEST_BODY_CACHE_FILTER = Integer.MIN_VALUE + 500;

    int API_ENCRYPT_FILTER = REQUEST_BODY_CACHE_FILTER + 1;

    // OrderedRequestContextFilter 預設為 -105，用於國際化上下文等等

    int TENANT_CONTEXT_FILTER = - 104; // 需要保證在 ApiAccessLogFilter 前面

    int API_ACCESS_LOG_FILTER = -103; // 需要保證在 RequestBodyCacheFilter 後面

    int XSS_FILTER = -102;  // 需要保證在 RequestBodyCacheFilter 後面

    // Spring Security Filter 預設為 -100，可見 org.springframework.boot.autoconfigure.security.SecurityProperties 配置屬性類

    int TENANT_SECURITY_FILTER = -99; // 需要保證在 Spring Security 過濾器後面

    int FLOWABLE_FILTER = -98; // 需要保證在 Spring Security 過濾後面

    int DEMO_FILTER = Integer.MAX_VALUE;

}
