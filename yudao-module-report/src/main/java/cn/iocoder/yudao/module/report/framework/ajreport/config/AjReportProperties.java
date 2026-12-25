package cn.iocoder.yudao.module.report.framework.ajreport.config;

import cn.hutool.core.util.StrUtil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.HashMap;
import java.util.Map;

/**
 * AJ-Report 設定項
 *
 * @author 芋道原始碼
 */
@ConfigurationProperties(prefix = AjReportProperties.PREFIX)
@Validated
@Data
public class AjReportProperties {

    /**
     * 配置字首
     */
    public static final String PREFIX = "yudao.report.ajreport";

    /**
     * 分享訪問權杖請求頭的佔位符，供匿名介面的 @RequestHeader 使用：取 {@link Share#getTokenHeader()} 的配置，預設為預設請求頭
     */
    public static final String SHARE_TOKEN_HEADER_PLACEHOLDER = "${" + PREFIX + ".share.token-header:" + Share.DEFAULT_TOKEN_HEADER + "}";

    /**
     * SQL 限制
     */
    @Valid
    private Sql sql = new Sql();
    /**
     * HTTP 請求
     */
    @Valid
    private Http http = new Http();
    /**
     * 分享
     */
    @Valid
    private Share share = new Share();
    /**
     * Excel 報表：只有可選的字型路徑，沒有需要啟動時驗證的取值
     */
    private Excel excel = new Excel();
    /**
     * 資料集結果快取
     */
    @Valid
    private Cache cache = new Cache();

    /**
     * 資料集結果快取（AF.07）：每個資料集的快取時長由資料集的 cacheTime 配置，預設 0 不快取；這裡是全域性上限與容量。
     * 目前節點記憶體快取，生效範圍見 AjDataSetResultCache
     */
    @Data
    public static class Cache {

        /**
         * 快取時長上限，單位：秒；資料集配置的時長超過它時按它生效；0 表示全域性關閉結果快取
         */
        @Min(value = 0, message = PREFIX + ".cache.max-ttl-seconds 不能小於 0（0 表示關閉結果快取）")
        private int maxTtlSeconds = 3600;
        /**
         * 所有快取結果的總行數上限，超過時淘汰最久未用的
         */
        @Min(value = 1, message = PREFIX + ".cache.max-total-rows 不能小於 1")
        private int maxTotalRows = 100000;
        /**
         * 單次結果的行數上限，超過時不快取
         */
        @Min(value = 1, message = PREFIX + ".cache.max-entry-rows 不能小於 1")
        private int maxEntryRows = 5000;

    }

    /**
     * SQL 查詢配置，預設值同 AJ-Report：不限行數、不設超時、不設只讀
     */
    @Data
    public static class Sql {

        /**
         * 單次查詢最多行數，超過時報錯；0 表示不限制（同 AJ-Report）
         */
        @Min(value = 0, message = PREFIX + ".sql.max-rows 不能小於 0（0 表示不限制）")
        private int maxRows = 0;
        /**
         * 單條語句超時，單位：秒；0 表示不設定（同 AJ-Report）
         */
        @Min(value = 0, message = PREFIX + ".sql.query-timeout-seconds 不能小於 0（0 表示不設定）")
        private int queryTimeoutSeconds = 0;
        /**
         * 是否以只讀連線執行查詢（只讀、關閉自動提交、結束後回滾）；預設 false（同 AJ-Report）
         */
        private boolean readOnly = false;

    }

    /**
     * HTTP 請求配置，預設值同 AJ-Report 的 spring.http-client.pool（HttpClientPoolConfig）
     */
    @Data
    public static class Http {

        /**
         * 連線超時，單位：毫秒
         */
        @Min(value = 0, message = PREFIX + ".http.connect-timeout-ms 不能小於 0")
        private int connectTimeoutMs = 2000;
        /**
         * 讀取超時，單位：毫秒
         */
        @Min(value = 0, message = PREFIX + ".http.read-timeout-ms 不能小於 0")
        private int readTimeoutMs = 30000;
        /**
         * 從連線池取得連線的超時，單位：毫秒
         */
        @Min(value = 0, message = PREFIX + ".http.connection-request-timeout-ms 不能小於 0")
        private int connectionRequestTimeoutMs = 200;
        /**
         * 失敗重試次數：連線重設等 IO 異常時重試，超時、連線被拒、域名解析失敗、SSL 異常不重試
         */
        @Min(value = 0, message = PREFIX + ".http.retry-times 不能小於 0")
        private int retryTimes = 2;
        /**
         * 連線池最大連線數
         */
        @Min(value = 1, message = PREFIX + ".http.max-total-connect 不能小於 1")
        private int maxTotalConnect = 1000;
        /**
         * 連線池單個路由的最大連線數
         */
        @Min(value = 1, message = PREFIX + ".http.max-connect-per-route 不能小於 1")
        private int maxConnectPerRoute = 200;
        /**
         * 長連線保持時間，單位：秒；響應頭 Keep-Alive 帶 timeout 時以響應頭為準，其次是 {@link #keepAliveTargetHost}
         */
        private int keepAliveSeconds = 60;
        /**
         * 按目標主機覆蓋長連線保持時間，key 為主機名（不區分大小寫），value 單位：秒；
         * 優先順序同 AJ-Report：響應頭 Keep-Alive 的 timeout > 這裡的主機配置 > {@link #keepAliveSeconds}。
         * 主機名帶點時 properties 寫法為 keep-alive-target-host[api.example.com]=5
         */
        private Map<String, Integer> keepAliveTargetHost = new HashMap<>();
        /**
         * 是否信任所有 HTTPS 證書並跳過主機名驗證，同 AJ-Report
         */
        private boolean trustAllSsl = true;
        /**
         * 響應體上限，單位：位元組；0 表示不限制（同 AJ-Report）
         */
        @Min(value = 0, message = PREFIX + ".http.max-response-bytes 不能小於 0（0 表示不限制）")
        private int maxResponseBytes = 0;

    }

    @Data
    public static class Share {

        /**
         * 攜帶訪問權杖的預設請求頭，與前端 share/access.ts 一致
         */
        public static final String DEFAULT_TOKEN_HEADER = "Aj-Share-Token";
        /**
         * 分享權杖金鑰的最小長度
         */
        public static final int TOKEN_SECRET_MIN_LENGTH = 32;
        /**
         * 未配置 {@link #tokenSecret} 時，派生簽名金鑰的固定用途字首：與載荷裡的種子摘要（只對種子做 SHA-256）區分開
         *
         * 派生金鑰 = SHA-256(本字首 + 原始 token_seed)。字首不是金鑰，保密性來自每條分享私有的 32 位元組隨機種子
         */
        public static final String TOKEN_SIGNING_KEY_DOMAIN = "yudao:ajreport:share-access-token:hs256:";

        /**
         * 分享訪問權杖的簽名金鑰，可選；配置時長度 ≥ 32
         *
         * 不配置時，每條分享用自己私有的隨機 token_seed 派生簽名金鑰，同一個庫的各節點、重啟前後一致，無需額外配置。
         * 配置後所有分享共用它簽名；訪問權杖用 HS256 簽名，金鑰太短可以離線暴力破解後偽造任意分享的權杖，
         * 32 個字元對應 HS256 建議的 256 位金鑰長度
         */
        private String tokenSecret;
        /**
         * 攜帶訪問權杖的請求頭；改動時前端 share/access.ts 要一起改
         */
        @NotBlank(message = PREFIX + ".share.token-header 不能為空")
        private String tokenHeader = DEFAULT_TOKEN_HEADER;
        /**
         * 匿名訪問權杖有效期，單位：秒
         */
        @Min(value = 1, message = PREFIX + ".share.access-token-ttl-seconds 不能小於 1")
        private int accessTokenTtlSeconds = 900;
        /**
         * 分享碼最多輸錯次數
         */
        @Min(value = 1, message = PREFIX + ".share.verify-max-failures 不能小於 1")
        private int verifyMaxFailures = 5;
        /**
         * 輸錯超限後的鎖定時間，單位：秒
         */
        @Min(value = 1, message = PREFIX + ".share.verify-lock-seconds 不能小於 1")
        private int verifyLockSeconds = 600;

        /**
         * 驗證分享權杖金鑰：未配置時合法；配置時不能為空白（Hutool 判空，全形空格、NBSP 等也算空白），長度不小於 {@link #TOKEN_SECRET_MIN_LENGTH}
         *
         * @return 是否合法
         */
        @AssertTrue(message = "AJ 報表的 " + PREFIX + ".share.token-secret（分享訪問權杖的簽名金鑰）配置時，長度不小於 "
                + TOKEN_SECRET_MIN_LENGTH + "；不需要時整項刪除")
        public boolean isTokenSecretValid() {
            return tokenSecret == null
                    || (StrUtil.isNotBlank(tokenSecret) && tokenSecret.length() >= TOKEN_SECRET_MIN_LENGTH);
        }

    }

    @Data
    public static class Excel {

        /**
         * PDF 匯出用的中文字型檔案
         */
        private String pdfFontPath;

    }

}
