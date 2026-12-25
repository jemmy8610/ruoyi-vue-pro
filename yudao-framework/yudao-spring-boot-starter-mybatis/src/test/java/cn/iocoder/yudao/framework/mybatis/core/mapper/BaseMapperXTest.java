package cn.iocoder.yudao.framework.mybatis.core.mapper;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.DialectFactory;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link BaseMapperX} 限量查詢的單元測試
 *
 * 不連線資料庫：透過 JDK 動態代理執行 default 方法，記錄傳給 MyBatis Plus 的分頁引數
 *
 * @author 芋道原始碼
 */
public class BaseMapperXTest {

    @Test
    public void testSelectListLimitN_limit() {
        FakeMapper fake = new FakeMapper(List.of("a", "b"));
        QueryWrapper<String> wrapper = new QueryWrapper<String>()
                .select("id", "name")
                .eq("status", 1)
                .orderByDesc("id");
        String sqlSegment = wrapper.getSqlSegment();

        // 呼叫
        List<String> list = fake.mapper.selectListLimitN(wrapper, 5);
        // 斷言：第 1 頁、每頁 5 條、不執行 COUNT、不追加排序
        assertEquals(List.of("a", "b"), list);
        assertEquals(1, fake.invocations);
        assertEquals(1, fake.page.getCurrent());
        assertEquals(5, fake.page.getSize());
        assertFalse(fake.page.searchCount());
        assertTrue(fake.page.orders().isEmpty());
        // 斷言：條件、排序、投影均不變，行數限制交給分頁外掛生成
        assertSame(wrapper, fake.wrapper);
        assertEquals(sqlSegment, wrapper.getSqlSegment());
        assertEquals("id,name", wrapper.getSqlSelect());
        assertFalse(wrapper.getSqlSegment().toUpperCase().contains("LIMIT"));
    }

    @Test
    public void testSelectListLimitN_zero() {
        FakeMapper fake = new FakeMapper(List.of("a"));

        // 呼叫，並斷言：不查詢，避免分頁外掛按不分頁處理而查詢全表
        List<String> list = fake.mapper.selectListLimitN(new QueryWrapper<String>().orderByDesc("id"), 0);
        assertTrue(list.isEmpty());
        assertEquals(0, fake.invocations);
    }

    @Test
    public void testSelectListLimitN_negative() {
        FakeMapper fake = new FakeMapper(List.of("a"));

        // 呼叫，並斷言：分頁外掛會把負數的 size 視為不分頁，因此直接拒絕
        assertThrows(IllegalArgumentException.class,
                () -> fake.mapper.selectListLimitN(new QueryWrapper<String>().orderByDesc("id"), -1));
        assertEquals(0, fake.invocations);
    }

    @Test
    public void testSelectFirstOne() {
        FakeMapper fake = new FakeMapper(List.of("a", "b"));
        QueryWrapper<String> wrapper = new QueryWrapper<String>().eq("status", 1).orderByAsc("id");

        // 呼叫，並斷言：只取 1 條，返回第 1 條
        assertEquals("a", fake.mapper.selectFirstOne(wrapper));
        assertEquals(1, fake.invocations);
        assertEquals(1, fake.page.getCurrent());
        assertEquals(1, fake.page.getSize());
        assertFalse(fake.page.searchCount());
        assertSame(wrapper, fake.wrapper);
    }

    @Test
    public void testSelectFirstOne_empty() {
        FakeMapper fake = new FakeMapper(Collections.emptyList());

        // 呼叫，並斷言：不存在時返回 null
        assertNull(fake.mapper.selectFirstOne(new QueryWrapper<String>().orderByAsc("id")));
        assertEquals(1, fake.invocations);
    }

    /**
     * 分頁外掛按執行連線識別的資料庫型別生成的分頁語句（第 1 頁的 offset 為 0），均可被 JSqlParser 解析
     *
     * 注意：SQL Server 的 OFFSET FETCH 要求原語句有 ORDER BY，因此呼叫方必須設定排序
     */
    @Test
    public void testPaginationDialect() throws Exception {
        String sql = "SELECT id, name FROM system_users WHERE status = ? ORDER BY id DESC";

        // MySQL、OSCAR 神通等：LIMIT
        assertEquals(sql + " LIMIT ?", paginate(DbType.MYSQL, sql));
        assertEquals(sql + " LIMIT ?", paginate(DbType.OSCAR, sql));
        // PostgreSQL、H2、人大金倉、openGauss、瀚高等：LIMIT
        assertEquals(sql + " LIMIT ?", paginate(DbType.POSTGRE_SQL, sql));
        assertEquals(sql + " LIMIT ?", paginate(DbType.H2, sql));
        assertEquals(sql + " LIMIT ?", paginate(DbType.KINGBASE_ES, sql));
        assertEquals(sql + " LIMIT ?", paginate(DbType.OPENGAUSS, sql));
        assertEquals(sql + " LIMIT ?", paginate(DbType.HIGH_GO, sql));
        // Oracle、達夢：ROWNUM 包裹原語句，先排序後取行，相容 Oracle 11g
        String oracle = "SELECT * FROM ( SELECT TMP.*, ROWNUM ROW_ID FROM ( " + sql
                + " ) TMP WHERE ROWNUM <=?) WHERE ROW_ID > ?";
        assertEquals(oracle, paginate(DbType.ORACLE, sql));
        assertEquals(oracle, paginate(DbType.DM, sql));
        // SQL Server 2012+：OFFSET FETCH 直接追加在 ORDER BY 之後
        assertEquals(sql + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", paginate(DbType.SQL_SERVER, sql));

        for (DbType dbType : List.of(DbType.MYSQL, DbType.POSTGRE_SQL, DbType.ORACLE, DbType.SQL_SERVER)) {
            assertNotNull(CCJSqlParserUtil.parse(paginate(dbType, sql)), dbType.name());
        }
    }

    private static String paginate(DbType dbType, String sql) {
        return DialectFactory.getDialect(dbType).buildPaginationSql(sql, 0, 5).getDialectSql();
    }

    /**
     * 基於 JDK 動態代理的 {@link BaseMapperX}：default 方法真實執行，selectList(IPage, Wrapper) 記錄引數並返回固定結果
     *
     * @author 芋道原始碼
     */
    private static class FakeMapper implements InvocationHandler {

        private final List<String> records;
        private final BaseMapperX<String> mapper;
        private IPage<?> page;
        private Wrapper<?> wrapper;
        private int invocations;

        @SuppressWarnings("unchecked")
        FakeMapper(List<String> records) {
            this.records = records;
            this.mapper = (BaseMapperX<String>) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{BaseMapperX.class}, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            if ("selectList".equals(method.getName()) && args != null && args.length == 2
                    && args[0] instanceof IPage && args[1] instanceof Wrapper) {
                invocations++;
                page = (IPage<?>) args[0];
                wrapper = (Wrapper<?>) args[1];
                return records;
            }
            throw new UnsupportedOperationException(method.getName());
        }

    }

}
