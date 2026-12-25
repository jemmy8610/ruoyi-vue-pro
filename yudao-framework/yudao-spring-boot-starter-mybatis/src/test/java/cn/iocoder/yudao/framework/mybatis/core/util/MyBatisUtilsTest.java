package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.SortingField;
import cn.iocoder.yudao.framework.mybatis.core.query.MPJLambdaWrapperX;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MyBatisUtils} 的單元測試
 */
public class MyBatisUtilsTest {

    @Test
    public void testBuildPage_offset() {
        // 準備引數
        long offset = 3;
        long size = 10;

        // 呼叫
        Page<Object> page = MyBatisUtils.buildPage(offset, size, false);

        // 斷言
        assertEquals(3L, page.offset());
        assertEquals(10L, page.getSize());
        assertFalse(page.searchCount());
    }

    @Test
    public void testBuildPage_negativeOffset() {
        // 準備引數
        long offset = -1;
        long size = 10;

        // 呼叫
        Page<Object> page = MyBatisUtils.buildPage(offset, size, true);

        // 斷言
        assertEquals(0L, page.offset());
        assertEquals(10L, page.getSize());
        assertTrue(page.searchCount());
        assertEquals(0L, MyBatisUtils.buildPage(0, 10, false).offset());
    }

    @Test
    public void testBuildPage_largeOffset() {
        // 準備引數
        long offset = (long) Integer.MAX_VALUE + 3;

        // 呼叫
        Page<Object> page = MyBatisUtils.buildPage(offset, 10, false);

        // 斷言
        assertEquals(offset, page.offset());
        assertEquals(Long.MAX_VALUE, MyBatisUtils.buildPage(Long.MAX_VALUE, 10, false).offset());
    }

    @Test
    public void testBuildPage_sortingFields() {
        // 準備引數
        PageParam pageParam = new PageParam();
        pageParam.setPageNo(2);
        pageParam.setPageSize(20);
        List<SortingField> sortingFields = Arrays.asList(
                new SortingField("userName", SortingField.ORDER_ASC),
                new SortingField("u.id", SortingField.ORDER_DESC),
                new SortingField("name desc", SortingField.ORDER_DESC));

        // 呼叫
        Page<Object> page = MyBatisUtils.buildPage(pageParam, sortingFields);

        // 斷言
        assertEquals(2, page.getCurrent());
        assertEquals(20, page.getSize());
        assertEquals(20, page.offset());
        assertEquals(2, page.orders().size());
        assertOrderItem(page.orders().get(0), "user_name", true);
        assertOrderItem(page.orders().get(1), "u.id", false);
    }

    @Test
    public void testAddOrder_queryWrapper() {
        // 準備引數
        QueryWrapper<Object> query = new QueryWrapper<>();
        List<SortingField> sortingFields = Arrays.asList(
                new SortingField("userName", SortingField.ORDER_ASC),
                new SortingField("u.id", SortingField.ORDER_DESC),
                new SortingField("name;drop", SortingField.ORDER_ASC));

        // 呼叫
        MyBatisUtils.addOrder(query, sortingFields);

        // 斷言
        assertEquals(" ORDER BY user_name ASC,u.id DESC", query.getSqlSegment());
    }

    @Test
    public void testAddOrder_lambdaQueryWrapper() {
        // 準備引數
        LambdaQueryWrapper<Object> query = new LambdaQueryWrapper<>();
        List<SortingField> sortingFields = Arrays.asList(
                new SortingField("userName", SortingField.ORDER_ASC),
                new SortingField("u.id", SortingField.ORDER_DESC),
                new SortingField("name`", SortingField.ORDER_ASC));

        // 呼叫
        MyBatisUtils.addOrder(query, sortingFields);

        // 斷言
        assertEquals(" ORDER BY user_name ASC, u.id DESC", query.getSqlSegment());
    }

    @Test
    public void testAddOrder_lambdaQueryWrapper_invalidSortingFields() {
        // 準備引數
        LambdaQueryWrapper<Object> query = new LambdaQueryWrapper<>();
        List<SortingField> sortingFields = Arrays.asList(
                new SortingField("name desc", SortingField.ORDER_ASC),
                new SortingField("name;drop", SortingField.ORDER_DESC));

        // 呼叫
        MyBatisUtils.addOrder(query, sortingFields);

        // 斷言
        assertEquals("", query.getSqlSegment());
    }

    @Test
    public void testAddOrder_mpjLambdaWrapper() {
        // 準備引數
        MPJLambdaWrapperX<TestDO> query = new MPJLambdaWrapperX<>();

        // 呼叫
        MyBatisUtils.addOrder(query, TestDO::getName,
                new SortingField("name", SortingField.ORDER_ASC));

        // 斷言
        assertTrue(query.getSqlSegment().contains("ORDER BY"));
        assertTrue(query.getSqlSegment().contains("name ASC"));
    }

    @Test
    public void testOrderDirection() {
        // 準備引數
        String ascOrder = SortingField.ORDER_ASC;
        String descOrder = SortingField.ORDER_DESC;

        // 呼叫
        boolean asc = MyBatisUtils.isAscOrder(ascOrder);
        boolean desc = MyBatisUtils.isAscOrder(descOrder);
        String ascDirection = MyBatisUtils.getOrderDirection(ascOrder);
        String descDirection = MyBatisUtils.getOrderDirection(descOrder);
        String defaultDirection = MyBatisUtils.getOrderDirection(null);

        // 斷言
        assertTrue(asc);
        assertFalse(desc);
        assertEquals("ASC", ascDirection);
        assertEquals("DESC", descDirection);
        assertEquals("DESC", defaultDirection);
    }

    @Test
    public void testFindInSet() {
        // 呼叫，並斷言各資料庫範本保持原有引數序號和列名
        assertEquals("FIND_IN_SET({0}, websites) <> 0",
                MyBatisUtils.findInSet(DbType.MYSQL, "websites", 0));
        // MariaDB：與 MySQL 相同；JdbcUtils 按產品名或原生驅動 URL 識別為 MARIADB
        assertEquals("FIND_IN_SET({0}, websites) <> 0",
                MyBatisUtils.findInSet(DbType.MARIADB, "websites", 0));
        assertEquals("POSITION(',' || CAST({0} AS VARCHAR) || ',' IN ',' || websites || ',') > 0",
                MyBatisUtils.findInSet(DbType.H2, "websites", 0));
        assertEquals("INSTR(',' || t.websites || ',', ',' || {0} || ',') > 0",
                MyBatisUtils.findInSet(DbType.ORACLE, "t.websites", 0));
        assertEquals("POSITION(',' || CAST({1} AS VARCHAR) || ',' IN ',' || websites || ',') > 0",
                MyBatisUtils.findInSet(DbType.POSTGRE_SQL, "websites", 1));
        assertEquals("CHARINDEX(',' + CAST({2} AS varchar(255)) + ',', ',' + websites + ',') > 0",
                MyBatisUtils.findInSet(DbType.SQL_SERVER, "websites", 2));
        assertEquals("POSITION(',' || CAST({0} AS VARCHAR) || ',' IN ',' || websites || ',') > 0",
                MyBatisUtils.findInSet(DbType.GAUSS_DB, "websites", 0));
        assertEquals("POSITION(',' || CAST({0} AS VARCHAR) || ',' IN ',' || websites || ',') > 0",
                MyBatisUtils.findInSet(DbType.OPENGAUSS, "websites", 0));
    }

    @Test
    public void testFindInSet_invalidColumnName() {
        // 呼叫，並斷言異常
        assertThrows(IllegalArgumentException.class,
                () -> MyBatisUtils.findInSet(DbType.MYSQL, "websites;drop table system_tenant", 0));
        assertThrows(IllegalArgumentException.class,
                () -> MyBatisUtils.findInSet(DbType.MYSQL, "FIND_IN_SET(value, websites)", 0));
    }

    @Test
    public void testFindInSet_invalidParamIndex() {
        // 呼叫，並斷言異常
        assertThrows(IllegalArgumentException.class,
                () -> MyBatisUtils.findInSet(DbType.MYSQL, "websites", -1));
    }

    @Test
    public void testFindInSet_multipleValues() {
        // 呼叫，並斷言多個值使用獨立引數序號；空集合拒絕生成條件
        assertEquals("FIND_IN_SET({0}, tag_ids) <> 0 OR FIND_IN_SET({1}, tag_ids) <> 0",
                MyBatisUtils.findInSet(DbType.MYSQL, "tag_ids", Arrays.asList(1L, 2L)));
        assertThrows(IllegalArgumentException.class,
                () -> MyBatisUtils.findInSet(DbType.MYSQL, "tag_ids", Collections.emptyList()));
    }

    @Test
    public void testFindInSet_applyBindsValue() {
        // 準備引數
        QueryWrapper<Object> query = new QueryWrapper<>();
        String value = "test' OR 1 = 1";

        // 呼叫
        query.apply(MyBatisUtils.findInSet(DbType.MYSQL, "to_mails", 0), value);

        // 斷言：SQL 片段裡只有 MyBatis Plus 引數佔位，使用者輸入不會被直接拼接進去
        assertEquals("(FIND_IN_SET(#{ew.paramNameValuePairs.MPGENVAL1}, to_mails) <> 0)",
                query.getSqlSegment());
        assertFalse(query.getSqlSegment().contains(value));
        assertEquals(value, query.getParamNameValuePairs().get("MPGENVAL1"));
    }

    @Test
    public void testFindInSet_applyBindsMultipleValues() {
        // 準備引數
        QueryWrapper<Object> query = new QueryWrapper<>();
        String value1 = "1' OR 1 = 1";
        String value2 = "2' OR 1 = 1";

        // 呼叫
        query.apply(MyBatisUtils.findInSet(DbType.MYSQL, "tag_ids", 0)
                + " OR " + MyBatisUtils.findInSet(DbType.MYSQL, "tag_ids", 1), value1, value2);

        // 斷言：多個引數都由 MyBatis Plus 生成佔位符，不拼接使用者輸入
        assertEquals("(FIND_IN_SET(#{ew.paramNameValuePairs.MPGENVAL1}, tag_ids) <> 0"
                        + " OR FIND_IN_SET(#{ew.paramNameValuePairs.MPGENVAL2}, tag_ids) <> 0)",
                query.getSqlSegment());
        assertFalse(query.getSqlSegment().contains(value1));
        assertFalse(query.getSqlSegment().contains(value2));
        assertEquals(value1, query.getParamNameValuePairs().get("MPGENVAL1"));
        assertEquals(value2, query.getParamNameValuePairs().get("MPGENVAL2"));
    }

    @Test
    public void testSafeColumnName_boundaries() {
        // 準備引數
        List<String> validColumns = Arrays.asList("a", "_", "9", "u.id", "A9_._b2", "a.b.c");
        List<String> invalidColumns = Arrays.asList("", ".a", "a.", "a..b", "a b", "a\n", "中文", "a;drop", "`a`");

        // 呼叫，並斷言
        for (String valid : validColumns) {
            assertTrue(MyBatisUtils.isSafeColumnName(valid), valid);
        }
        for (String invalid : invalidColumns) {
            assertFalse(MyBatisUtils.isSafeColumnName(invalid), invalid);
        }
        assertFalse(MyBatisUtils.isSafeColumnName(null));
    }

    @Test
    public void testBuildPage_longSegmentedColumn() {
        // 準備引數
        String valid = "a.".repeat(10_000) + "a";

        // 呼叫
        Page<Object> page = MyBatisUtils.buildPage(new PageParam(),
                Collections.singletonList(new SortingField(valid, SortingField.ORDER_ASC)));

        // 斷言
        assertEquals(1, page.orders().size());
        assertEquals(valid, page.orders().get(0).getColumn());
        assertTrue(MyBatisUtils.buildPage(new PageParam(),
                Collections.singletonList(new SortingField(valid + ".", SortingField.ORDER_ASC))).orders().isEmpty());
    }

    private void assertOrderItem(OrderItem orderItem, String column, boolean asc) {
        assertEquals(column, orderItem.getColumn());
        assertEquals(asc, orderItem.isAsc());
    }

    private static class TestDO {

        private String name;

        public String getName() {
            return name;
        }

    }

}
