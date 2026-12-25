package cn.iocoder.yudao.framework.mybatis.core.injector;

import com.baomidou.mybatisplus.core.injector.AbstractMethod;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.toolkit.sql.SqlScriptUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.ibatis.executor.keygen.KeyGenerator;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.mapping.StatementType;

/**
 * 鎖定讀使用的內建查詢，見 BaseMapperX 的 selectOneForUpdate、selectListForUpdate、selectFirstOneForUpdate 方法
 *
 * 按 {@link Kind} 分為三類，均不在 Mapper 介面上宣告，由 BaseMapperX 透過 SqlSession 呼叫：
 * 1. {@link Kind#LOCK}：按原條件（可選再加主鍵）加鎖查詢，末尾為 FOR UPDATE
 * 2. {@link Kind#LOCK_FIRST}：按原條件、原排序加鎖查詢首行，末尾為 LIMIT 1 FOR UPDATE
 * 3. {@link Kind#FIRST_IDS}：按原條件、原排序（未設定時按主鍵）查詢首行主鍵，行數限制由分頁外掛生成，不加鎖；
 *    僅用於 Oracle 的首行鎖定（Oracle 的 FOR UPDATE 不能與 ROWNUM、FETCH FIRST 一起使用）
 *
 * SQL Server 不支援 FOR UPDATE、LIMIT，由 {@link cn.iocoder.yudao.framework.mybatis.core.interceptor.ForUpdateInnerInterceptor}
 * 在所有解析 SQL 的外掛之後改寫；該攔截器只處理 SqlSource 為 {@link LockSqlSource} 的內建查詢
 *
 * 1. 條件：Wrapper 的實體條件、普通條件（整體加括號，OR 條件也均受主鍵限制）、邏輯刪除，與 MyBatis Plus 的 selectList 一致；
 *    不使用 Wrapper 的 last、groupBy、having，由呼叫方驗證
 * 2. 列與結果：加鎖查詢沿用 selectList 的查詢列（含 Wrapper 的 select）、resultMap；主鍵查詢的結果為主鍵型別
 * 3. 快取：每次執行前清空一級快取、且不使用二級快取，避免鎖定前後讀到快取的結果
 *
 * @author 芋道原始碼
 */
public class SelectForUpdateMethod extends AbstractMethod {

    /**
     * 加鎖查詢的主鍵引數名
     */
    public static final String PARAM_ID = "id";

    private final Kind kind;

    public SelectForUpdateMethod(Kind kind) {
        super(kind.getMethod());
        this.kind = kind;
    }

    @Override
    public MappedStatement injectMappedStatement(Class<?> mapperClass, Class<?> modelClass, TableInfo tableInfo) {
        // 1. 沒有主鍵的表，無法查詢首行主鍵
        if (kind == Kind.FIRST_IDS && !tableInfo.havePK()) {
            return null;
        }
        // 2. 拼接 SQL：查詢列 + 條件 + 排序與鎖定；首行主鍵查詢只查詢主鍵列
        String columns = kind == Kind.FIRST_IDS ? tableInfo.getKeyColumn() : sqlSelectColumns(tableInfo, true);
        String sql = "<script>" + sqlFirst() + " SELECT " + columns + " FROM " + tableInfo.getTableName()
                + NEWLINE + sqlWhere(tableInfo) + NEWLINE + sqlTail(tableInfo) + sqlComment() + NEWLINE + "</script>";
        // 3. 使用 LockSqlSource 標記為鎖定讀的內建查詢，供 ForUpdateInnerInterceptor 識別
        SqlSource sqlSource = new LockSqlSource(kind, super.createSqlSource(configuration, sql, modelClass));
        // 4. 註冊 MappedStatement：首行主鍵查詢的結果為主鍵型別，其它為實體（沿用表的 resultMap）
        if (kind == Kind.FIRST_IDS) {
            return addSelectMappedStatementForOther(mapperClass, methodName, sqlSource, tableInfo.getKeyType());
        }
        return addSelectMappedStatementForTable(mapperClass, methodName, sqlSource, tableInfo);
    }

    /**
     * 條件：實體條件 + 普通條件（加括號） + [主鍵] + 邏輯刪除
     *
     * @param tableInfo 表資訊
     * @return WHERE 指令碼
     */
    private String sqlWhere(TableInfo tableInfo) {
        // 實體條件：Wrapper 設定了 entity 時生效
        String entityWhere = SqlScriptUtils.convertIf(tableInfo.getAllSqlWhere(true, true, true, WRAPPER_ENTITY_DOT),
                WRAPPER_ENTITY + " != null", true);
        // 普通條件：整體加括號，避免 OR 條件繞過後面的主鍵、邏輯刪除條件
        String normalWhere = SqlScriptUtils.convertIf(" AND (${" + WRAPPER_DOT + "expression.normal.sqlSegment})",
                WRAPPER_DOT + "nonEmptyOfNormal", true);
        // 主鍵：僅加鎖查詢、且表有主鍵時，按傳入的主鍵限制，用於 Oracle 的首行鎖定
        String idWhere = kind == Kind.LOCK && tableInfo.havePK() ? NEWLINE + SqlScriptUtils.convertIf(
                " AND " + tableInfo.getKeyColumn() + " = " + SqlScriptUtils.safeParam(PARAM_ID), PARAM_ID + " != null", true) : "";
        // 拼接邏輯刪除條件，由 <where> 去除開頭多餘的 AND
        return SqlScriptUtils.convertWhere(entityWhere + NEWLINE + normalWhere + idWhere
                + NEWLINE + tableInfo.getLogicDeleteSql(true, true));
    }

    // DONE @AI：方法內 註解；（處理：已按主鍵查詢、加鎖查詢兩種情況補充註解）
    /**
     * 排序與鎖定：
     * 1. 加鎖查詢：Wrapper 的排序（未設定時不排序，避免改變資料庫的加鎖範圍） + FOR UPDATE；首行再加 LIMIT 1
     * 2. 主鍵查詢：Wrapper 的排序；未設定時按主鍵排序，保證鎖定前後讀取的首行一致
     *
     * @param tableInfo 表資訊
     * @return ORDER BY 等指令碼
     */
    private String sqlTail(TableInfo tableInfo) {
        String orderBy = " ${" + WRAPPER_DOT + "expression.orderBy.sqlSegment}";
        // 情況一：首行主鍵查詢，不加鎖；未設定排序時按主鍵排序
        if (kind == Kind.FIRST_IDS) {
            return SqlScriptUtils.convertChoose(WRAPPER_DOT + "expression.orderBy.isEmpty()",
                    " ORDER BY " + tableInfo.getKeyColumn(), orderBy);
        }
        // 情況二：加鎖查詢，只使用 Wrapper 的排序，末尾為 FOR UPDATE；首行為 LIMIT 1 FOR UPDATE
        return SqlScriptUtils.convertIf(orderBy, "!" + WRAPPER_DOT + "expression.orderBy.isEmpty()", true)
                + NEWLINE + (kind == Kind.LOCK_FIRST ? "LIMIT 1 FOR UPDATE" : "FOR UPDATE");
    }

    // DONE @AI：方法內 註解；（處理：已補充同名 MappedStatement 跳過注入的註解，保留 flushCache、useCache 的說明）
    @Override
    protected MappedStatement addMappedStatement(Class<?> mapperClass, String id, SqlSource sqlSource,
                                                 SqlCommandType sqlCommandType, Class<?> parameterType,
                                                 String resultMap, Class<?> resultType, KeyGenerator keyGenerator,
                                                 String keyProperty, String keyColumn) {
        // 已透過 XML、註解等定義同名的 MappedStatement 時，不重複注入
        String statementName = mapperClass.getName() + DOT + id;
        if (configuration.hasStatement(statementName, false)) {
            logger.warn(LEFT_SQ_BRACKET + statementName + "] Has been loaded by XML or SqlProvider or Mybatis's Annotation, so ignoring this injection for [" + getClass() + RIGHT_SQ_BRACKET);
            return null;
        }
        // 與父類相比：flushCache 為 true、useCache 為 false
        return builderAssistant.addMappedStatement(id, sqlSource, StatementType.PREPARED, sqlCommandType,
                null, null, null, parameterType, resultMap, resultType,
                null, true, false, false, keyGenerator, keyProperty, keyColumn,
                configuration.getDatabaseId(), languageDriver, null);
    }

    /**
     * 內建查詢的型別
     */
    @Getter
    @AllArgsConstructor
    public enum Kind {

        /**
         * 加鎖查詢：按原條件、可選的主鍵加鎖，返回實體
         */
        LOCK("_forUpdateLock"),
        /**
         * 首行加鎖查詢：按原條件、原排序加鎖第 1 條，返回實體
         */
        LOCK_FIRST("_forUpdateLockFirst"),
        /**
         * 首行主鍵查詢：按原條件、原排序查詢第 1 條的主鍵，不加鎖，返回主鍵
         */
        FIRST_IDS("_forUpdateFirstIds");

        /**
         * 方法名，即 MappedStatement 編號中 Mapper 之後的部分
         */
        private final String method;

    }

    /**
     * 內建查詢的 SqlSource：標記 MappedStatement 為鎖定讀的內建查詢，SQL 由原 SqlSource 生成
     *
     * MyBatis Plus Join 等外掛複製 MappedStatement 時保留同一個 SqlSource，標記仍然有效
     */
    @SuppressWarnings("ClassCanBeRecord")
    @Getter
    @AllArgsConstructor
    public static class LockSqlSource implements SqlSource {

        /**
         * 內建查詢的型別
         */
        private final Kind kind;
        /**
         * 原 SqlSource
         */
        private final SqlSource delegate;

        @Override
        public BoundSql getBoundSql(Object parameterObject) {
            return delegate.getBoundSql(parameterObject);
        }

    }

}
