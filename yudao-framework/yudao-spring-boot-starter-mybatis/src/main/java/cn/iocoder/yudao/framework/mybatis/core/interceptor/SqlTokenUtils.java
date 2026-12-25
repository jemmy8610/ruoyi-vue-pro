package cn.iocoder.yudao.framework.mybatis.core.interceptor;

import com.baomidou.mybatisplus.extension.parser.JsqlParserGlobal;
import lombok.Value;
import lombok.experimental.Accessors;
import lombok.experimental.UtilityClass;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.parser.Token;
import net.sf.jsqlparser.statement.Statement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 按 JSqlParser 的 token 位置修改原 SQL 的工具類
 *
 * 只替換識別出的 token，不使用 JSqlParser 重新生成整條 SQL，保留原有的字串、註解、提示與格式
 *
 * @author 芋道原始碼
 */
@UtilityClass
class SqlTokenUtils {

    /**
     * 解析 SQL，保留 token 位置
     *
     * 注意：不使用 {@link JsqlParserGlobal#parse(String)}，其快取返回反序列化後的語句，不包含 token 位置，也不能被修改
     *
     * @param sql SQL
     * @return 語句
     * @throws JSQLParserException 解析失敗
     */
    static Statement parse(String sql) throws JSQLParserException {
        return CCJSqlParserUtil.parse(sql, JsqlParserGlobal.getExecutorService(), null);
    }

    /**
     * 計算每行的起始位置，與 JavaCC 的行號規則一致：\r\n、\r、\n 均為換行
     *
     * @param sql SQL
     * @return 每行的起始位置，下標為行號減 1
     */
    static int[] lineStarts(String sql) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '\r' && i + 1 < sql.length() && sql.charAt(i + 1) == '\n') {
                i++;
                starts.add(i + 1);
            } else if (c == '\r' || c == '\n') {
                starts.add(i + 1);
            }
        }
        return starts.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * 獲得 token 在 SQL 中的起始位置，並驗證原文與 token 一致
     *
     * @param sql        SQL
     * @param lineStarts {@link #lineStarts(String)} 的結果
     * @param token      token
     * @return 起始位置
     */
    static int begin(String sql, int[] lineStarts, Token token) {
        if (token.beginLine < 1 || token.beginLine > lineStarts.length) {
            throw new IllegalStateException("無法定位 SQL 中的 token：" + token.image);
        }
        // JavaCC 的列號從 1 開始，製表符按 1 列計算
        int offset = lineStarts[token.beginLine - 1] + token.beginColumn - 1;
        if (offset < 0 || !sql.startsWith(token.image, offset)) {
            throw new IllegalStateException("無法定位 SQL 中的 token：" + token.image);
        }
        return offset;
    }

    /**
     * 獲得 token 在 SQL 中的結束位置（不含）
     *
     * @param sql        SQL
     * @param lineStarts {@link #lineStarts(String)} 的結果
     * @param token      token
     * @return 結束位置
     */
    static int end(String sql, int[] lineStarts, Token token) {
        return begin(sql, lineStarts, token) + token.image.length();
    }

    /**
     * 按位置替換 SQL；相同位置的相同替換隻執行一次，其它重疊的替換視為錯誤
     *
     * @param sql     SQL
     * @param patches 替換
     * @return 替換後的 SQL
     */
    static String apply(String sql, List<Patch> patches) {
        List<Patch> sorted = new ArrayList<>(patches);
        sorted.sort(Comparator.comparingInt(Patch::start).thenComparingInt(Patch::end));
        List<Patch> distinct = new ArrayList<>();
        for (Patch patch : sorted) {
            Patch last = distinct.isEmpty() ? null : distinct.get(distinct.size() - 1);
            if (patch.equals(last)) {
                continue;
            }
            if (last != null && patch.start() < last.end()) {
                throw new IllegalStateException("SQL 修改位置重疊：" + last + "、" + patch);
            }
            distinct.add(patch);
        }
        // 從後向前替換，前面的位置不受影響
        StringBuilder builder = new StringBuilder(sql);
        for (int i = distinct.size() - 1; i >= 0; i--) {
            Patch patch = distinct.get(i);
            builder.replace(patch.start(), patch.end(), patch.replacement());
        }
        return builder.toString();
    }

    /**
     * 替換：將 [start, end) 替換為 replacement；start 等於 end 時為插入
     */
    @Value
    @Accessors(fluent = true)
    static class Patch {

        /**
         * 起始位置
         */
        int start;
        /**
         * 結束位置（不含）
         */
        int end;
        /**
         * 替換的文字
         */
        String replacement;

    }

}
