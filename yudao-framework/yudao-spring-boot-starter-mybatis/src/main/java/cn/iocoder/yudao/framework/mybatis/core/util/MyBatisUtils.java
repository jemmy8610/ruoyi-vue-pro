package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.func.Func1;
import cn.hutool.core.lang.func.LambdaUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.SortingField;
import cn.iocoder.yudao.framework.mybatis.core.enums.DbTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.query.MPJLambdaWrapperX;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.core.toolkit.StringPool;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * MyBatis 工具類
 */
public class MyBatisUtils {

    private static final String MYSQL_ESCAPE_CHARACTER = "`";

    private static final Pattern SAFE_COLUMN_NAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]++(?:\\.[a-zA-Z0-9_]++)*+$");

    private static final String FIND_IN_SET_VALUE_PLACEHOLDER = "#{value}";

    private static final String FIND_IN_SET_COLUMN_PLACEHOLDER = "#{column}";

    public static <T> Page<T> buildPage(PageParam pageParam) {
        return buildPage(pageParam, null);
    }

    public static <T> Page<T> buildPage(PageParam pageParam, Collection<SortingField> sortingFields) {
        // 頁碼 + 數量
        Page<T> page = new Page<>(pageParam.getPageNo(), pageParam.getPageSize());
        page.setOptimizeJoinOfCountSql(false); // 關聯 issue：https://gitee.com/zhijiantianya/yudao-cloud/issues/ID2QLL
        // 排序欄位
        if (CollUtil.isNotEmpty(sortingFields)) {
            for (SortingField sortingField : sortingFields) {
                String columnName = buildSafeOrderColumn(sortingField.getField());
                if (columnName == null) {
                    continue;
                }
                page.addOrder(new OrderItem().setAsc(isAscOrder(sortingField.getOrder())).setColumn(columnName));
            }
        }
        return page;
    }

    /**
     * 構建指定偏移量的分頁物件
     *
     * @param offset 偏移量，負數按 0 處理，不要求是每頁條數的整數倍
     * @param size 每頁條數
     * @param searchCount 是否查詢總數
     * @param <T> 記錄型別
     * @return 分頁物件
     */
    public static <T> Page<T> buildPage(long offset, long size, boolean searchCount) {
        return new Page<T>(1, size, searchCount) {

            @Override
            public long offset() {
                return Math.max(offset, 0);
            }

        };
    }

    @SuppressWarnings("PatternVariableCanBeUsed")
    public static <T> void addOrder(Wrapper<T> wrapper, Collection<SortingField> sortingFields) {
        if (CollUtil.isEmpty(sortingFields)) {
            return;
        }
        if (wrapper instanceof QueryWrapper<T>) {
            QueryWrapper<T> query = (QueryWrapper<T>) wrapper;
            for (SortingField sortingField : sortingFields) {
                String columnName = buildSafeOrderColumn(sortingField.getField());
                if (columnName == null) {
                    continue;
                }
                query.orderBy(true, isAscOrder(sortingField.getOrder()), columnName);
            }
        } else if (wrapper instanceof LambdaQueryWrapper<T>) {
            // LambdaQueryWrapper 不直接支援字串欄位排序，使用 last 方法拼接 ORDER BY
            LambdaQueryWrapper<T> lambdaQuery = (LambdaQueryWrapper<T>) wrapper;
            StringBuilder orderBy = new StringBuilder();
            for (SortingField sortingField : sortingFields) {
                String columnName = buildSafeOrderColumn(sortingField.getField());
                if (columnName == null) {
                    continue;
                }
                if (StrUtil.isNotEmpty(orderBy)) {
                    orderBy.append(", ");
                }
                orderBy.append(columnName).append(" ").append(getOrderDirection(sortingField.getOrder()));
            }
            if (StrUtil.isNotEmpty(orderBy)) {
                lambdaQuery.last("ORDER BY " + orderBy);
            }
            // 另外個思路：https://blog.csdn.net/m0_59084856/article/details/138450913
        } else {
            throw new IllegalArgumentException("Unsupported wrapper type: " + wrapper.getClass().getName());
        }

    }

    public static <T, S> void addOrder(MPJLambdaWrapperX<T> wrapper, SFunction<S, ?> column,
                                       SortingField sortingField) {
        wrapper.orderBy(true, isAscOrder(sortingField.getOrder()), column);
    }

    public static boolean isAscOrder(String order) {
        return SortingField.ORDER_ASC.equals(order);
    }

    public static String getOrderDirection(String order) {
        return isAscOrder(order) ? "ASC" : "DESC";
    }

    /**
     * 將排序欄位轉換為下劃線列名，並驗證只包含安全字元，避免拼接到 ORDER BY 時產生 SQL 注入
     *
     * @param field 排序欄位
     * @return 列名；轉換結果為空或不安全時返回 null
     */
    private static String buildSafeOrderColumn(String field) {
        String columnName = StrUtil.toUnderlineCase(field);
        if (StrUtil.isEmpty(columnName) || !SAFE_COLUMN_NAME_PATTERN.matcher(columnName).matches()) {
            return null;
        }
        return columnName;
    }

    /**
     * 將攔截器新增到鏈中
     * 由於 MybatisPlusInterceptor 不支援新增攔截器，所以只能全量設定
     *
     * @param interceptor 鏈
     * @param inner       攔截器
     * @param index       位置
     */
    public static void addInterceptor(MybatisPlusInterceptor interceptor, InnerInterceptor inner, int index) {
        List<InnerInterceptor> inners = new ArrayList<>(interceptor.getInterceptors());
        inners.add(index, inner);
        interceptor.setInterceptors(inners);
    }

    /**
     * 獲得 Table 對應的表名
     * <p>
     * 相容 MySQL 轉義表名 `t_xxx`
     *
     * @param table 表
     * @return 去除轉移字元後的表名
     */
    public static String getTableName(Table table) {
        String tableName = table.getName();
        if (tableName.startsWith(MYSQL_ESCAPE_CHARACTER) && tableName.endsWith(MYSQL_ESCAPE_CHARACTER)) {
            tableName = tableName.substring(1, tableName.length() - 1);
        }
        return tableName;
    }

    /**
     * 構建 Column 物件
     *
     * @param tableName  表名
     * @param tableAlias 別名
     * @param column     欄位名
     * @return Column 物件
     */
    public static Column buildColumn(String tableName, Alias tableAlias, String column) {
        if (tableAlias != null) {
            tableName = tableAlias.getName();
        }
        return new Column(tableName + StringPool.DOT + column);
    }

    /**
     * 跨資料庫的 find_in_set 實現
     *
     * @param columnName 欄位名稱
     * @return sql
     */
    public static String findInSet(String columnName) {
        return findInSet(columnName, 0);
    }

    /**
     * 跨資料庫的 find_in_set 實現，適用於同一個 apply 語句中有多個引數的場景
     *
     * @param columnName 欄位名稱
     * @param paramIndex apply 引數序號
     * @return sql
     */
    public static String findInSetWithParamIndex(String columnName, int paramIndex) {
        return findInSet(columnName, paramIndex);
    }

    /**
     * 跨資料庫的 find_in_set 實現，適用於同一欄位匹配多個引數的場景
     *
     * 每個引數生成一個 find_in_set 條件，並使用 OR 連線。
     *
     * @param columnName 欄位名稱
     * @param values 引數集合
     * @return sql
     */
    public static String findInSet(String columnName, Collection<?> values) {
        return findInSet(JdbcUtils.getDbType(), columnName, values);
    }

    static String findInSet(DbType dbType, String columnName, Collection<?> values) {
        if (CollUtil.isEmpty(values)) {
            throw new IllegalArgumentException("Values cannot be empty");
        }
        return IntStream.range(0, values.size())
                .mapToObj(index -> findInSet(dbType, columnName, index))
                .collect(Collectors.joining(" OR "));
    }

    private static String findInSet(String columnName, int paramIndex) {
        DbType dbType = JdbcUtils.getDbType();
        return findInSet(dbType, columnName, paramIndex);
    }

    static String findInSet(DbType dbType, String columnName, int paramIndex) {
        if (!isSafeColumnName(columnName)) {
            throw new IllegalArgumentException("Invalid column name: " + columnName);
        }
        if (paramIndex < 0) {
            throw new IllegalArgumentException("Invalid param index: " + paramIndex);
        }
        return DbTypeEnum.getFindInSetTemplate(dbType)
                .replace(FIND_IN_SET_COLUMN_PLACEHOLDER, columnName)
                .replace(FIND_IN_SET_VALUE_PLACEHOLDER, "{" + paramIndex + "}");
    }

    /**
     * 判斷表名或列名是否只包含字母、數字、下劃線及層級分隔點
     *
     * @param columnName 表名或列名，可帶表別名字首
     * @return 是否滿足安全識別符號格式
     */
    static boolean isSafeColumnName(String columnName) {
        return StrUtil.isNotEmpty(columnName) && SAFE_COLUMN_NAME_PATTERN.matcher(columnName).matches();
    }

    /**
     * 將駝峰命名轉換為下劃線命名
     *
     * 使用場景：
     * 1. <a href="https://gitee.com/zhijiantianya/ruoyi-vue-pro/pulls/1357/files">fix:修復"商品統計聚合函式的別名與排序欄位不符"導致的 SQL 異常</a>
     *
     * @param func 欄位名函式(駝峰命名)
     * @return 欄位名(下劃線命名)
     */
    public static <T> String toUnderlineCase(Func1<T, ?> func) {
        String fieldName = LambdaUtil.getFieldName(func);
        return StrUtil.toUnderlineCase(fieldName);
    }

}
