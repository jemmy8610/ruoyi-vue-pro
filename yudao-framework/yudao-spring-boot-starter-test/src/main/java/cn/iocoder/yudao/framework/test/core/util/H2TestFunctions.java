package cn.iocoder.yudao.framework.test.core.util;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 單元測試，H2 函式工具類：補充 H2 不支援、但業務 SQL 用到的 MySQL 函式
 *
 * 目前只有 DATE_FORMAT，由 SqlInitializationTestConfiguration 在執行初始化指令碼前註冊
 *
 * @author 芋道原始碼
 */
public class H2TestFunctions {

    /**
     * H2 的資料庫產品名
     */
    private static final String H2_PRODUCT_NAME = "H2";

    /**
     * 註冊函式別名。資料來源不是 H2 時不執行，重複註冊時不報錯
     *
     * 別名按大寫 DATE_FORMAT 註冊。單元測試的 H2 連線串帶 DATABASE_TO_UPPER=false，函式名區分大小寫，SQL 裡要寫成大寫
     *
     * @param dataSource 資料來源
     */
    public static void register(DataSource dataSource) {
        new JdbcTemplate(dataSource).execute((ConnectionCallback<Void>) connection -> {
            if (!H2_PRODUCT_NAME.equals(connection.getMetaData().getDatabaseProductName())) {
                return null;
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE ALIAS IF NOT EXISTS DATE_FORMAT FOR \""
                        + H2TestFunctions.class.getName() + ".dateFormat\"");
            }
            return null;
        });
    }

    /**
     * 為 H2 查詢提供 MySQL DATE_FORMAT 的能力
     *
     * 只支援 %Y（四位年）、%m（兩位月）、%d（兩位日）三個佔位符，可以和分隔符任意組合，例如 %Y-%m-%d、%Y%m、%Y-%m。
     * 其它佔位符直接報錯，避免查詢結果和 MySQL 不一致
     *
     * @param time   時間
     * @param format MySQL 的格式
     * @return 格式化後的時間；時間或格式為 NULL 時返回 NULL，和 MySQL 一致
     */
    public static String dateFormat(Timestamp time, String format) {
        if (time == null || format == null) {
            return null;
        }
        LocalDateTime dateTime = time.toLocalDateTime();
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < format.length(); i++) {
            char ch = format.charAt(i);
            // 情況一：普通字元，原樣輸出
            if (ch != '%') {
                result.append(ch);
                continue;
            }
            // 情況二：佔位符，取 % 的下一個字元
            String specifier = format.substring(i, Math.min(i + 2, format.length()));
            i++;
            // 補零固定用 Locale.ROOT：預設 Locale 是阿拉伯語等時，String.format 會輸出非 ASCII 數字
            switch (specifier) {
                case "%Y":
                    result.append(String.format(Locale.ROOT, "%04d", dateTime.getYear()));
                    break;
                case "%m":
                    result.append(String.format(Locale.ROOT, "%02d", dateTime.getMonthValue()));
                    break;
                case "%d":
                    result.append(String.format(Locale.ROOT, "%02d", dateTime.getDayOfMonth()));
                    break;
                default:
                    throw new IllegalArgumentException("H2 的 DATE_FORMAT 只支援 %Y、%m、%d，不支援 " + specifier);
            }
        }
        return result.toString();
    }

}
