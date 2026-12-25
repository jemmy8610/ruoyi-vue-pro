package cn.iocoder.yudao.framework.mybatis.core.mapper;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants;
import cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.pojo.SortablePageParam;
import cn.iocoder.yudao.framework.common.pojo.SortingField;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.common.util.object.PageUtils;
import cn.iocoder.yudao.framework.mybatis.core.injector.SelectForUpdateMethod;
import cn.iocoder.yudao.framework.mybatis.core.util.CaseInsensitiveResultMap;
import cn.iocoder.yudao.framework.mybatis.core.util.JdbcUtils;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.segments.MergeSegments;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.MapperProxyMetadata;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.MybatisUtils;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.github.yulichang.base.MPJBaseMapper;
import com.github.yulichang.interfaces.MPJBaseJoin;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.binding.MapperMethod;
import org.apache.ibatis.exceptions.TooManyResultsException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 在 MyBatis Plus 的 BaseMapper 的基礎上拓展，提供更多的能力
 *
 * 1. {@link BaseMapper} 為 MyBatis Plus 的基礎介面，提供基礎的 CRUD 能力
 * 2. {@link MPJBaseMapper} 為 MyBatis Plus Join 的基礎介面，提供連表 Join 能力
 */
public interface BaseMapperX<T> extends MPJBaseMapper<T> {

    /**
     * Wrapper 的 set(column, null, mapping) 使用：顯式宣告 VARCHAR 型別
     *
     * 原因：未指定 jdbcType 時，null 值按 MyBatis 的 jdbcTypeForNull（預設 OTHER）傳入，Oracle、達夢等資料庫可能報錯
     */
    String JDBC_TYPE_VARCHAR = "jdbcType=VARCHAR";
    /**
     * Wrapper 的 set(column, null, mapping) 使用：顯式宣告 INTEGER 型別，用於整數欄位
     *
     * 原因：同 {@link #JDBC_TYPE_VARCHAR}；整數欄位不能用 VARCHAR，否則 PostgreSQL 等強型別資料庫會報型別不匹配
     */
    String JDBC_TYPE_INTEGER = "jdbcType=INTEGER";
    /**
     * Wrapper 的 set(column, null, mapping) 使用：顯式宣告 DOUBLE 型別，用於浮點數欄位
     *
     * 原因：同 {@link #JDBC_TYPE_INTEGER}
     */
    String JDBC_TYPE_DOUBLE = "jdbcType=DOUBLE";

    default PageResult<T> selectPage(SortablePageParam pageParam, @Param("ew") Wrapper<T> queryWrapper) {
        return selectPage(pageParam, pageParam.getSortingFields(), queryWrapper);
    }

    default PageResult<T> selectPage(PageParam pageParam, @Param("ew") Wrapper<T> queryWrapper) {
        return selectPage(pageParam, null, queryWrapper);
    }

    default PageResult<T> selectPage(PageParam pageParam, Collection<SortingField> sortingFields, @Param("ew") Wrapper<T> queryWrapper) {
        // 特殊：不分頁，直接查詢全部
        if (PageParam.PAGE_SIZE_NONE.equals(pageParam.getPageSize())) {
            MyBatisUtils.addOrder(queryWrapper, sortingFields);
            List<T> list = selectList(queryWrapper);
            return PageUtils.buildPageResult(pageParam, list);
        }

        // MyBatis Plus 查詢
        IPage<T> mpPage = MyBatisUtils.buildPage(pageParam, sortingFields);
        selectPage(mpPage, queryWrapper);
        // 轉換返回
        return new PageResult<>(mpPage.getRecords(), mpPage.getTotal());
    }

    default <D> PageResult<D> selectJoinPage(PageParam pageParam, Class<D> clazz, MPJLambdaWrapper<T> lambdaWrapper) {
        // 特殊：不分頁，直接查詢全部
        if (PageParam.PAGE_SIZE_NONE.equals(pageParam.getPageSize())) {
            List<D> list = selectJoinList(clazz, lambdaWrapper);
            return PageUtils.buildPageResult(pageParam, list);
        }

        // MyBatis Plus Join 查詢
        IPage<D> mpPage = MyBatisUtils.buildPage(pageParam);
        mpPage = selectJoinPage(mpPage, clazz, lambdaWrapper);
        // 轉換返回
        return new PageResult<>(mpPage.getRecords(), mpPage.getTotal());
    }

    /**
     * 執行分頁查詢並返回結果。
     *
     * @param pageParam 分頁引數，包含頁碼、每頁條數和排序欄位資訊。如果 pageSize 為 {@link PageParam#PAGE_SIZE_NONE}，則不分頁，直接查詢所有資料。
     * @param clazz     結果集的型別
     * @param lambdaWrapper MyBatis Plus Join 查詢條件包裝器
     * @param <D>       結果集的泛型型別
     * @return 返回分頁查詢的結果，包括總記錄數和目前頁的資料列表
     */
    default <D> PageResult<D> selectJoinPage(SortablePageParam pageParam, Class<D> clazz, MPJLambdaWrapper<T> lambdaWrapper) {
        // 特殊：不分頁，直接查詢全部
        if (PageParam.PAGE_SIZE_NONE.equals(pageParam.getPageSize())) {
            List<D> list = selectJoinList(clazz, lambdaWrapper);
            return PageUtils.buildPageResult(pageParam, list);
        }

        // MyBatis Plus Join 查詢
        IPage<D> mpPage = MyBatisUtils.buildPage(pageParam, pageParam.getSortingFields());
        mpPage = selectJoinPage(mpPage, clazz, lambdaWrapper);
        // 轉換返回
        return new PageResult<>(mpPage.getRecords(), mpPage.getTotal());
    }

    default <DTO> PageResult<DTO> selectJoinPage(PageParam pageParam, Class<DTO> resultTypeClass, MPJBaseJoin<T> joinQueryWrapper) {
        IPage<DTO> mpPage = MyBatisUtils.buildPage(pageParam);
        selectJoinPage(mpPage, resultTypeClass, joinQueryWrapper);
        // 轉換返回
        return new PageResult<>(mpPage.getRecords(), mpPage.getTotal());
    }

    @Override
    @SuppressWarnings("unchecked")
    default Map<String, Object> selectJoinMap(@Param(Constants.WRAPPER) MPJBaseJoin<T> wrapper) {
        return selectJoinOne(CaseInsensitiveResultMap.class, wrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    default List<Map<String, Object>> selectJoinMaps(@Param(Constants.WRAPPER) MPJBaseJoin<T> wrapper) {
        return (List<Map<String, Object>>) ((Object) selectJoinList(CaseInsensitiveResultMap.class, wrapper));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    default <P extends IPage<Map<String, Object>>> P selectJoinMapsPage(P page, @Param(Constants.WRAPPER) MPJBaseJoin<T> wrapper) {
        return (P) selectJoinPage((IPage) page, CaseInsensitiveResultMap.class, wrapper);
    }

    default T selectOne(String field, Object value) {
        return selectOne(new QueryWrapper<T>().eq(field, value));
    }

    default T selectOne(SFunction<T, ?> field, Object value) {
        return selectOne(new LambdaQueryWrapper<T>().eq(field, value));
    }

    default T selectOne(String field1, Object value1, String field2, Object value2) {
        return selectOne(new QueryWrapper<T>().eq(field1, value1).eq(field2, value2));
    }

    default T selectOne(SFunction<T, ?> field1, Object value1, SFunction<T, ?> field2, Object value2) {
        return selectOne(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2));
    }

    default T selectOne(SFunction<T, ?> field1, Object value1, SFunction<T, ?> field2, Object value2,
                        SFunction<T, ?> field3, Object value3) {
        return selectOne(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2).eq(field3, value3));
    }

    // ========== 鎖定讀：需要在事務中呼叫；Wrapper 不能使用 last、groupBy、having、引數別名 ==========

    /**
     * 獲得滿足條件的一條記錄，並使用 FOR UPDATE 鎖定。
     *
     * 注意：需要在事務中呼叫，否則鎖會立即釋放；多於 1 條時丟擲 {@link TooManyResultsException}（已鎖定的記錄在事務結束時釋放）
     *
     * @param queryWrapper 查詢條件
     * @return 實體
     */
    default T selectOneForUpdate(LambdaQueryWrapper<T> queryWrapper) {
        List<T> list = selectListForUpdate(queryWrapper);
        if (list.size() > 1) {
            throw new TooManyResultsException("Expected one result (or null) to be returned by selectOneForUpdate(), but found: " + list.size());
        }
        return CollUtil.getFirst(list);
    }

    default T selectOneForUpdate(SFunction<T, ?> field, Object value) {
        return selectOneForUpdate(new LambdaQueryWrapper<T>().eq(field, value));
    }

    default T selectOneForUpdate(SFunction<T, ?> field1, Object value1, SFunction<T, ?> field2, Object value2) {
        return selectOneForUpdate(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2));
    }

    default T selectOneForUpdate(SFunction<T, ?> field1, Object value1, SFunction<T, ?> field2, Object value2,
                                 SFunction<T, ?> field3, Object value3) {
        return selectOneForUpdate(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2).eq(field3, value3));
    }

    /**
     * 獲得滿足條件的全部記錄，並使用 FOR UPDATE 鎖定。
     *
     * 注意：需要在事務中呼叫，否則鎖會立即釋放；返回順序為 queryWrapper 的排序，未設定時不排序
     *
     * @param queryWrapper 查詢條件
     * @return 實體列表
     */
    default List<T> selectListForUpdate(LambdaQueryWrapper<T> queryWrapper) {
        return selectListByForUpdateMethod(SelectForUpdateMethod.Kind.LOCK, queryWrapper, null);
    }

    default List<T> selectListForUpdate(SFunction<T, ?> field, Object value) {
        return selectListForUpdate(new LambdaQueryWrapper<T>().eq(field, value));
    }

    default List<T> selectListForUpdate(SFunction<T, ?> field, Collection<?> values) {
        if (CollUtil.isEmpty(values)) {
            return CollUtil.newArrayList();
        }
        return selectListForUpdate(new LambdaQueryWrapper<T>().in(field, values));
    }

    /**
     * 獲得滿足條件的第 1 條記錄，並使用 FOR UPDATE 鎖定。
     *
     * 注意：需要在事務中呼叫，否則鎖會立即釋放；queryWrapper 未設定排序時，為任意一條滿足條件的記錄（只適合判斷是否存在）
     *
     * Oracle 不支援 LIMIT 1 FOR UPDATE（Oracle 的 FOR UPDATE 也不能與行數限制一起使用），改為多次查詢：
     * 1. 按原條件、原排序查詢首行主鍵（候選），不加鎖；不存在時返回 null
     * 2. 按原條件、且主鍵等於候選主鍵加鎖查詢，不限制行數；候選已不滿足條件時重試
     * 3. 鎖定後重新查詢首行主鍵，與候選相同才返回；不同（例如其它事務已提交了排序更靠前的記錄）時重試，最多
     *    5 次後丟擲 {@link GlobalErrorCodeConstants#LOCKED}
     * 要求實際執行的連線隔離層級為 READ COMMITTED，否則鎖定後無法讀到其它事務已提交的記錄，
     * 由 {@link cn.iocoder.yudao.framework.mybatis.core.interceptor.ForUpdateInnerInterceptor} 驗證
     *
     * 其它資料庫為單條 LIMIT 1 FOR UPDATE（SQL Server 改寫為 TOP (1) 與 WITH (UPDLOCK, ROWLOCK)）
     *
     * @param queryWrapper 查詢條件
     * @return 實體
     */
    // DONE @AI：方法內註解噢；（處理：已按“情況一 非 Oracle 單條鎖定、情況二 Oracle 2.1～2.3 候選、加鎖、重讀”補充步驟註解）
    default T selectFirstOneForUpdate(LambdaQueryWrapper<T> queryWrapper) {
        // 情況一：非 Oracle，單條 LIMIT 1 FOR UPDATE 鎖定首行（SQL Server 由 ForUpdateInnerInterceptor 改寫）
        DbType dbType = JdbcUtils.getDbType();
        // DONE @AI：ObjectUtils notequals any；（處理：已改為 ObjectUtils.notEqualsAny，dbType 為 null 時與原取反寫法一致，均走單條鎖定）
        if (ObjectUtils.notEqualsAny(dbType, DbType.ORACLE, DbType.ORACLE_12C)) {
            return CollUtil.getFirst(selectListByForUpdateMethod(SelectForUpdateMethod.Kind.LOCK_FIRST, queryWrapper, null));
        }

        // 情況二：Oracle，按“查詢候選主鍵、按主鍵加鎖、重新讀取首行主鍵”重試，最多 5 次
        int maxAttempts = 5;
        for (int i = 0; i < maxAttempts; i++) {
            // DONE @AI：getFirst 是不是可以簡化下；看看其它地方，是不是也有地方；（處理：候選、重讀主鍵與返回的鎖定行均改為 CollUtil.getFirst；是否鎖定到候選仍按列表是否為空判斷）
            // 2.1 查詢首行主鍵作為候選，不加鎖；主鍵不為 null，取不到時即沒有滿足條件的記錄
            Object id = CollUtil.getFirst(selectListByForUpdateMethod(SelectForUpdateMethod.Kind.FIRST_IDS, queryWrapper, null));
            if (id == null) {
                return null;
            }
            // 2.2 按原條件、且主鍵等於候選加鎖；列表為空說明候選已不滿足條件，重試
            // 注意：以列表是否為空判斷是否鎖定到候選，不能以元素判斷：查詢列均為 NULL 時，MyBatis 返回的元素為 null
            List<T> lockRows = selectListByForUpdateMethod(SelectForUpdateMethod.Kind.LOCK, queryWrapper, id);
            if (CollUtil.isEmpty(lockRows)) {
                continue;
            }
            // 2.3 鎖定後重新讀取首行主鍵，與候選相同才返回鎖定的記錄（查詢列均為 NULL 時為 null）；不同時重試
            Object latestId = CollUtil.getFirst(selectListByForUpdateMethod(SelectForUpdateMethod.Kind.FIRST_IDS, queryWrapper, null));
            if (Objects.equals(id, latestId)) {
                return CollUtil.getFirst(lockRows);
            }
        }
        throw ServiceExceptionUtil.exception(GlobalErrorCodeConstants.LOCKED);
    }

    // DONE @AI：方法內註解噢；（處理：已補充驗證、構建引數、執行內建查詢三步註解）
    /**
     * 執行鎖定讀的內建查詢，見 {@link SelectForUpdateMethod}
     *
     * @param kind         內建查詢的型別
     * @param queryWrapper 查詢條件
     * @param id           主鍵；僅 {@link SelectForUpdateMethod.Kind#LOCK} 使用，為 null 時不限制
     * @return 實體或主鍵列表
     */
    private <E> List<E> selectListByForUpdateMethod(SelectForUpdateMethod.Kind kind, LambdaQueryWrapper<T> queryWrapper,
                                                    Object id) {
        // 1. 驗證查詢條件
        checkForUpdateWrapper(queryWrapper);
        // 2. 構建引數：查詢條件、主鍵；首行主鍵查詢由分頁外掛限制為 1 條，不查詢總數
        MapperMethod.ParamMap<Object> param = new MapperMethod.ParamMap<>();
        param.put(Constants.WRAPPER, queryWrapper);
        param.put(SelectForUpdateMethod.PARAM_ID, id);
        if (kind == SelectForUpdateMethod.Kind.FIRST_IDS) {
            param.put("page", MyBatisUtils.buildPage(0, 1, false));
        }
        // 3. 透過 SqlSession 執行內建查詢：未在 Mapper 介面宣告，MappedStatement 編號為 Mapper 介面名 + 方法名
        MapperProxyMetadata mapperProxyMetadata = MybatisUtils.getMapperProxy(this);
        return mapperProxyMetadata.getSqlSession().selectList(
                mapperProxyMetadata.getMapperInterface().getName() + Constants.DOT + kind.getMethod(), param);
    }

    // DONE @AI：方法內註解噢；（處理：已補充 last、groupBy/having、引數別名的驗證註解）
    // DONE @AI：notequals；isNotEmpty 等等，減少取反；（處理：已改為 ObjectUtil.notEqual、CollUtil.isNotEmpty）
    /**
     * 驗證鎖定讀的查詢條件：內建查詢只使用實體條件、普通條件與排序
     *
     * @param queryWrapper 查詢條件
     */
    private void checkForUpdateWrapper(LambdaQueryWrapper<T> queryWrapper) {
        if (queryWrapper == null) {
            throw new IllegalArgumentException("鎖定讀的查詢條件不能為空");
        }
        // 驗證 last：設定 last 時，Wrapper 的 SQL 片段比條件表示式多出 last 部分
        MergeSegments expression = queryWrapper.getExpression();
        if (ObjectUtil.notEqual(queryWrapper.getSqlSegment(), expression.getSqlSegment())) {
            throw new IllegalArgumentException("鎖定讀的查詢條件不能使用 last");
        }
        // 驗證 groupBy、having：內建查詢不生成這兩部分
        if (CollUtil.isNotEmpty(expression.getGroupBy()) || CollUtil.isNotEmpty(expression.getHaving())) {
            throw new IllegalArgumentException("鎖定讀的查詢條件不能使用 groupBy、having");
        }
        // 驗證引數別名：內建查詢的範本固定使用 ew 作為引數名
        if (ObjectUtil.notEqual(Constants.WRAPPER, queryWrapper.getParamAlias())) {
            throw new IllegalArgumentException("鎖定讀的查詢條件不能設定引數別名");
        }
    }

    /**
     * 取得滿足條件的第 1 條記錄
     *
     * 目的：解決併發場景下，插入多條記錄後，使用 selectOne 會報錯的問題
     *
     * @param field 欄位名
     * @param value 欄位值
     * @return 實體
     */
    default T selectFirstOne(SFunction<T, ?> field, Object value) {
        List<T> list = selectList(new LambdaQueryWrapper<T>().eq(field, value));
        return CollUtil.getFirst(list);
    }

    /**
     * 取得滿足條件的第 1 條記錄
     *
     * @param queryWrapper 查詢條件
     * @return 實體
     */
    default T selectFirstOne(LambdaQueryWrapper<T> queryWrapper) {
        return selectFirstOne((Wrapper<T>) queryWrapper);
    }

    default T selectFirstOne(SFunction<T, ?> field1, Object value1, SFunction<T, ?> field2, Object value2) {
        List<T> list = selectList(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2));
        return CollUtil.getFirst(list);
    }

    default T selectFirstOne(SFunction<T,?> field1, Object value1, SFunction<T,?> field2, Object value2,
                             SFunction<T,?> field3, Object value3) {
        List<T> list = selectList(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2).eq(field3, value3));
        return CollUtil.getFirst(list);
    }

    /**
     * 取得滿足條件的最新一條記錄
     * <p>
     * 目的：解決併發場景下，插入多條記錄後，使用 selectOne 會報錯的問題
     *
     * @param queryWrapper 查詢條件
     * @return 最新一條；不存在返回 null
     */
    default T selectLastOne(LambdaQueryWrapper<T> queryWrapper) {
        return CollUtil.getLast(selectList(queryWrapper));
    }

    /**
     * 取得滿足條件的第 1 條記錄，見 {@link #selectListLimitN(Wrapper, int)}
     *
     * @param queryWrapper 查詢條件
     * @return 第 1 條；不存在返回 null
     */
    default T selectFirstOne(Wrapper<T> queryWrapper) {
        return CollUtil.getFirst(selectListLimitN(queryWrapper, 1));
    }

    /**
     * 取得滿足條件的前 limit 條記錄
     *
     * 使用 MyBatis Plus 分頁外掛，按執行時連線的資料庫型別生成 LIMIT、ROWNUM、OFFSET FETCH 等語句，並且不執行 COUNT 查詢；
     * 保留 queryWrapper 的排序與 select 投影，不能再透過 last 追加行數限制
     *
     * 注意：SQL Server 的分頁語句要求有 ORDER BY，queryWrapper 需要設定排序
     *
     * @param queryWrapper 查詢條件
     * @param limit        條數，不能為負數；為 0 時不查詢，直接返回空列表
     * @return 記錄列表
     */
    default List<T> selectListLimitN(Wrapper<T> queryWrapper, int limit) {
        if (limit < 0) {
            // 分頁外掛會把負數的 size 視為不分頁，從而查詢全表
            throw new IllegalArgumentException("limit 不能為負數：" + limit);
        }
        if (limit == 0) {
            return CollUtil.newArrayList();
        }
        return selectPage(MyBatisUtils.<T>buildPage(0, limit, false), queryWrapper).getRecords();
    }

    default Long selectCount() {
        return selectCount(new QueryWrapper<>());
    }

    default Long selectCount(String field, Object value) {
        return selectCount(new QueryWrapper<T>().eq(field, value));
    }

    default Long selectCount(SFunction<T, ?> field, Object value) {
        return selectCount(new LambdaQueryWrapper<T>().eq(field, value));
    }

    default List<T> selectList() {
        return selectList(new QueryWrapper<>());
    }

    default List<T> selectList(String field, Object value) {
        return selectList(new QueryWrapper<T>().eq(field, value));
    }

    default List<T> selectList(SFunction<T, ?> field, Object value) {
        return selectList(new LambdaQueryWrapper<T>().eq(field, value));
    }

    default List<T> selectList(String field, Collection<?> values) {
        if (CollUtil.isEmpty(values)) {
            return CollUtil.newArrayList();
        }
        return selectList(new QueryWrapper<T>().in(field, values));
    }

    default List<T> selectList(SFunction<T, ?> field, Collection<?> values) {
        if (CollUtil.isEmpty(values)) {
            return CollUtil.newArrayList();
        }
        return selectList(new LambdaQueryWrapper<T>().in(field, values));
    }

    default List<T> selectList(SFunction<T, ?> field1, Object value1, SFunction<T, ?> field2, Object value2) {
        return selectList(new LambdaQueryWrapper<T>().eq(field1, value1).eq(field2, value2));
    }

    /**
     * 批次插入，適合大量資料插入
     *
     * @param entities 實體們
     */
    default Boolean insertBatch(Collection<T> entities) {
        // 特殊：SQL Server 批次插入後，取得 id 會報錯，因此透過迴圈處理
        DbType dbType = JdbcUtils.getDbType();
        if (JdbcUtils.isSQLServer(dbType)) {
            entities.forEach(this::insert);
            return CollUtil.isNotEmpty(entities);
        }
        return Db.saveBatch(entities);
    }

    /**
     * 批次插入，適合大量資料插入
     *
     * @param entities 實體們
     * @param size     插入數量 Db.saveBatch 預設為 1000
     */
    default Boolean insertBatch(Collection<T> entities, int size) {
        // 特殊：SQL Server 批次插入後，取得 id 會報錯，因此透過迴圈處理
        DbType dbType = JdbcUtils.getDbType();
        if (JdbcUtils.isSQLServer(dbType)) {
            entities.forEach(this::insert);
            return CollUtil.isNotEmpty(entities);
        }
        return Db.saveBatch(entities, size);
    }

    default int updateBatch(T update) {
        return update(update, new QueryWrapper<>());
    }

    default Boolean updateBatch(Collection<T> entities) {
        return Db.updateBatchById(entities);
    }

    default Boolean updateBatch(Collection<T> entities, int size) {
        return Db.updateBatchById(entities, size);
    }

    default int delete(String field, String value) {
        return delete(new QueryWrapper<T>().eq(field, value));
    }

    default int delete(SFunction<T, ?> field, Object value) {
        return delete(new LambdaQueryWrapper<T>().eq(field, value));
    }

    default int deleteBatch(SFunction<T, ?> field, Collection<?> values) {
        if (CollUtil.isEmpty(values)) {
            return 0;
        }
        return delete(new LambdaQueryWrapper<T>().in(field, values));
    }

}
