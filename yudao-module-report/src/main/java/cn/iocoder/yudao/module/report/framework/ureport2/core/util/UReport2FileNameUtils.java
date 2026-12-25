package cn.iocoder.yudao.module.report.framework.ureport2.core.util;

import cn.hutool.core.util.StrUtil;

/**
 * UReport2 範本名稱的工具類
 *
 * report_ureport_file.name 欄位使用 MySQL 的 utf8mb4_bin 排序規則，比較時區分大小寫，但屬於 PAD SPACE：
 * 尾部的 ASCII 空格會被忽略，例如說 demo.ureport.xml 與「demo.ureport.xml 」是同一條記錄。
 * 如果快取、Redis 版本號直接使用原始名稱，同一條記錄的不同寫法會對應不同的 key，
 * 導致透過別名刪除、儲存後，原名稱的快取沒有失效。
 *
 * 因此，所有使用範本名稱作為身份的地方（資料庫讀寫、範本快取、Redis 版本號），都需要先透過 {@link #normalize(String)} 規範化。
 * 只去掉尾部的 ASCII 空格，與資料庫的比較規則一致：不轉換大小寫、不去掉開頭的空格和其它空白字元
 *
 * @author 芋道原始碼
 */
public class UReport2FileNameUtils {

    /**
     * 資料庫儲存的範本名稱字首，例如說 db:demo.ureport.xml
     */
    public static final String PREFIX = "db:";

    /**
     * 增加儲存字首
     *
     * @param name 範本名稱，不包含儲存字首
     * @return 包含儲存字首的範本名稱
     */
    public static String addPrefix(String name) {
        return PREFIX + name;
    }

    /**
     * 移除儲存字首；不以字首開頭時，原樣返回
     *
     * @param file 範本名稱，可能包含儲存字首
     * @return 不包含儲存字首的範本名稱
     */
    public static String removePrefix(String file) {
        return StrUtil.removePrefix(file, PREFIX);
    }

    /**
     * 規範化範本名稱：去掉尾部的 ASCII 空格
     *
     * 既可以處理不包含儲存字首的名稱（例如說 demo.ureport.xml），也可以處理包含儲存字首的名稱（例如說 db:demo.ureport.xml）
     *
     * @param name 範本名稱
     * @return 規範化後的範本名稱；為 null 時返回 null
     */
    public static String normalize(String name) {
        if (name == null) {
            return null;
        }
        int end = name.length();
        while (end > 0 && name.charAt(end - 1) == ' ') {
            end--;
        }
        return end == name.length() ? name : name.substring(0, end);
    }

}
