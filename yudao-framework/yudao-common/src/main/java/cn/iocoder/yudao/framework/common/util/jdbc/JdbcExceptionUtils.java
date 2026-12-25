package cn.iocoder.yudao.framework.common.util.jdbc;

import cn.hutool.core.util.StrUtil;

import java.sql.SQLException;
import java.util.*;

/**
 * JDBC 異常工具類
 *
 * @author 芋道原始碼
 */
public class JdbcExceptionUtils {

    /**
     * 表示“表不存在”的 SQLState
     *
     * 1. 42S02：ANSI / ODBC 標準，MySQL（1146）、MariaDB、H2、SQL Server（jTDS）等使用
     * 2. S0002：X/Open 舊標準，SQL Server（208，mssql-jdbc）使用
     * 3. 42P01：PostgreSQL 的 undefined_table，openGauss、KingbaseES 等 PostgreSQL 相容資料庫同樣使用
     */
    private static final Set<String> TABLE_NOT_EXISTS_SQL_STATES = new HashSet<>(Arrays.asList("42S02", "S0002", "42P01"));

    /**
     * Oracle 的“表或檢視不存在”錯誤碼：ORA-00942，對應 SQLState 為通用的 42000，需要同時匹配錯誤碼
     */
    private static final int ORACLE_TABLE_NOT_EXISTS_ERROR_CODE = 942;
    private static final String ORACLE_TABLE_NOT_EXISTS_SQL_STATE = "42000";

    /**
     * 兜底的“表不存在”異常文案，相容未攜帶 SQLState 的場景（MySQL 的 Table 'xxx' doesn't exist）
     */
    private static final String TABLE_NOT_EXISTS_MESSAGE = "doesn't exist";

    /**
     * 判斷異常是否為“表不存在”
     *
     * 沿 cause 鏈、{@link SQLException#getNextException()} 鏈查詢，優先識別 SQLState、錯誤碼。
     * 僅在整條鏈都沒有有效 SQLState 時兜底匹配異常文案，避免外層包裝資訊覆蓋明確的資料庫錯誤。
     * 列不存在、許可權不足、語法錯誤等其它異常，都返回 false，由呼叫方原樣丟擲。
     *
     * @param throwable 異常
     * @return 是否表不存在
     */
    @SuppressWarnings("PatternVariableCanBeUsed") // 保持 JDK8 相容性
    public static boolean isTableNotExists(Throwable throwable) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Throwable> queue = new ArrayDeque<>();
        if (throwable != null) {
            queue.add(throwable);
        }
        boolean hasSqlState = false;
        boolean hasLegacyMessage = false;
        while (!queue.isEmpty()) {
            Throwable current = queue.poll();
            if (!visited.add(current)) { // 避免迴圈引用
                continue;
            }
            if (current instanceof SQLException) {
                SQLException sqlException = (SQLException) current;
                if (isTableNotExists(sqlException)) {
                    return true;
                }
                hasSqlState |= StrUtil.isNotBlank(sqlException.getSQLState());
                addIfNotNull(queue, sqlException.getNextException());
            }
            hasLegacyMessage |= StrUtil.contains(current.getMessage(), TABLE_NOT_EXISTS_MESSAGE);
            addIfNotNull(queue, current.getCause());
        }
        return !hasSqlState && hasLegacyMessage;
    }

    /**
     * 按 SQLState 判斷單個 SQLException 是否為“表不存在”；Oracle 的 SQLState 是通用的 42000，需同時匹配錯誤碼 942
     */
    private static boolean isTableNotExists(SQLException sqlException) {
        String sqlState = sqlException.getSQLState();
        if (TABLE_NOT_EXISTS_SQL_STATES.contains(sqlState)) {
            return true;
        }
        return sqlException.getErrorCode() == ORACLE_TABLE_NOT_EXISTS_ERROR_CODE
                && ORACLE_TABLE_NOT_EXISTS_SQL_STATE.equals(sqlState);
    }

    private static void addIfNotNull(Deque<Throwable> queue, Throwable throwable) {
        if (throwable != null) {
            queue.add(throwable);
        }
    }

}
