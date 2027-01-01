package cn.iocoder.yudao.module.orderfood.dal.mysql.desk;

import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 驗證 {@link DeskDO}、{@link DeskFloorDO}、{@link DeskCategoryDO} 對應的實際 MyBatis-Plus SQL
 * 皆可被 JSqlParser（{@link CCJSqlParserUtil}）與 {@link TenantLineInnerInterceptor} 正常解析與改寫，
 * 避免如 `number` 關鍵字觸發 {@code ParseException}。
 */
class DeskSqlParserTest {

    private static TableInfo deskTableInfo;
    private static TableInfo deskFloorTableInfo;
    private static TableInfo deskCategoryTableInfo;
    private static TenantLineInnerInterceptor tenantInterceptor;

    @BeforeAll
    static void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        deskTableInfo = TableInfoHelper.initTableInfo(assistant, DeskDO.class);
        deskFloorTableInfo = TableInfoHelper.initTableInfo(assistant, DeskFloorDO.class);
        deskCategoryTableInfo = TableInfoHelper.initTableInfo(assistant, DeskCategoryDO.class);

        tenantInterceptor = new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(1L);
            }

            @Override
            public boolean ignoreTable(String tableName) {
                return false;
            }
        });
    }

    @Test
    void testDeskDO_numberColumnIsQuoted() {
        TableFieldInfo numberField = deskTableInfo.getFieldList().stream()
                .filter(f -> "number".equals(f.getProperty()))
                .findFirst()
                .orElseThrow();
        assertEquals("`number`", numberField.getColumn());
        assertTrue(deskTableInfo.getAllSqlSelect().contains("`number`"));
    }

    @Test
    void testOrderfoodDesk_sqlParseAndTenantRewrite() throws Exception {
        String numberCol = findColumn(deskTableInfo, "number");
        String selectColumns = deskTableInfo.getAllSqlSelect();
        List<String> insertCols = insertColumns(deskTableInfo);
        String updateSet = updateSetClause(deskTableInfo);

        List<String> sqls = List.of(
                // DeskMapper.selectByStoreAndNumber
                "SELECT " + selectColumns + " FROM orderfood_desk WHERE deleted=0 AND (store_name = ? AND " + numberCol + " = ?)",
                // DeskMapper.selectByStoreAndNumbers
                "SELECT " + selectColumns + " FROM orderfood_desk WHERE deleted=0 AND (store_name = ? AND " + numberCol + " IN (?, ?))",
                // DeskMapper.selectPage / buildQuery
                "SELECT " + selectColumns + " FROM orderfood_desk WHERE deleted=0 AND (store_name = ? AND category_id = ? AND " + numberCol + " LIKE ? AND status = ? AND floor_id = ?) ORDER BY id DESC",
                // DeskMapper.selectFloorDeskCountMap
                "SELECT floor_id AS floor_id, COUNT(1) AS cnt FROM orderfood_desk WHERE deleted=0 AND (floor_id IS NOT NULL AND store_name = ?) GROUP BY floor_id",
                // DeskMapper.selectStoreNameList
                "SELECT DISTINCT store_name FROM orderfood_desk WHERE deleted=0",
                // DeskMapper.insert
                "INSERT INTO orderfood_desk (" + String.join(", ", insertCols) + ") VALUES (" + placeholders(insertCols.size()) + ")",
                // DeskMapper.updateById
                "UPDATE orderfood_desk SET " + updateSet + " WHERE id=? AND deleted=0",
                // DeskMapper.updateFloorByIds
                "UPDATE orderfood_desk SET floor_id=? WHERE deleted=0 AND (store_name = ? AND id IN (?, ?))"
        );

        for (String sql : sqls) {
            assertParseableAndTenantRewritten(sql);
        }
    }

    @Test
    void testOrderfoodDeskFloor_sqlParseAndTenantRewrite() throws Exception {
        String selectColumns = deskFloorTableInfo.getAllSqlSelect();
        List<String> insertCols = insertColumns(deskFloorTableInfo);
        String updateSet = updateSetClause(deskFloorTableInfo);

        List<String> sqls = List.of(
                // DeskFloorMapper.selectListByStore
                "SELECT " + selectColumns + " FROM orderfood_desk_floor WHERE deleted=0 AND (store_name = ? AND status = ?) ORDER BY sort_order ASC, id ASC",
                // DeskFloorMapper.selectByStoreAndName
                "SELECT " + selectColumns + " FROM orderfood_desk_floor WHERE deleted=0 AND (store_name = ? AND name = ?)",
                // DeskFloorMapper.selectActiveCountByStore
                "SELECT COUNT(*) FROM orderfood_desk_floor WHERE deleted=0 AND (store_name = ? AND status = ?)",
                // DeskFloorMapper.selectStoreNameList
                "SELECT DISTINCT store_name FROM orderfood_desk_floor WHERE deleted=0",
                // DeskFloorMapper.insert
                "INSERT INTO orderfood_desk_floor (" + String.join(", ", insertCols) + ") VALUES (" + placeholders(insertCols.size()) + ")",
                // DeskFloorMapper.updateById
                "UPDATE orderfood_desk_floor SET " + updateSet + " WHERE id=? AND deleted=0"
        );

        for (String sql : sqls) {
            assertParseableAndTenantRewritten(sql);
        }
    }

    @Test
    void testOrderfoodDeskCategory_sqlParseAndTenantRewrite() throws Exception {
        String selectColumns = deskCategoryTableInfo.getAllSqlSelect();
        List<String> insertCols = insertColumns(deskCategoryTableInfo);
        String updateSet = updateSetClause(deskCategoryTableInfo);

        List<String> sqls = List.of(
                // DeskCategoryMapper.selectPage / buildQuery
                "SELECT " + selectColumns + " FROM orderfood_desk_category WHERE deleted=0 AND (store_name = ? AND name LIKE ? AND status = ?) ORDER BY sort ASC, id DESC",
                // DeskCategoryMapper.selectSimpleList
                "SELECT " + selectColumns + " FROM orderfood_desk_category WHERE deleted=0 AND (status = ? AND store_name = ?) ORDER BY sort ASC, id ASC",
                // DeskCategoryMapper.selectByStoreAndName
                "SELECT " + selectColumns + " FROM orderfood_desk_category WHERE deleted=0 AND (store_name = ? AND name = ?) LIMIT 1",
                // DeskCategoryMapper.selectStoreNameList
                "SELECT DISTINCT store_name FROM orderfood_desk_category WHERE deleted=0",
                // DeskCategoryMapper.insert
                "INSERT INTO orderfood_desk_category (" + String.join(", ", insertCols) + ") VALUES (" + placeholders(insertCols.size()) + ")",
                // DeskCategoryMapper.updateById
                "UPDATE orderfood_desk_category SET " + updateSet + " WHERE id=? AND deleted=0"
        );

        for (String sql : sqls) {
            assertParseableAndTenantRewritten(sql);
        }
    }

    private static void assertParseableAndTenantRewritten(String sql) throws Exception {
        Statement statement = CCJSqlParserUtil.parse(sql);
        assertNotNull(statement, "JSqlParser should parse SQL: " + sql);

        String rewritten = tenantInterceptor.parserSingle(sql, null);
        assertNotNull(rewritten, "TenantLineInnerInterceptor should rewrite SQL: " + sql);
        assertTrue(rewritten.toLowerCase().contains("tenant_id"),
                "Rewritten SQL should include tenant_id: " + rewritten);
    }

    private static String findColumn(TableInfo tableInfo, String property) {
        return tableInfo.getFieldList().stream()
                .filter(f -> property.equals(f.getProperty()))
                .map(TableFieldInfo::getColumn)
                .findFirst()
                .orElseThrow();
    }

    private static List<String> insertColumns(TableInfo tableInfo) {
        return tableInfo.getFieldList().stream()
                .filter(f -> !f.isLogicDelete())
                .map(TableFieldInfo::getColumn)
                .toList();
    }

    private static String updateSetClause(TableInfo tableInfo) {
        return tableInfo.getFieldList().stream()
                .filter(f -> !f.isLogicDelete())
                .map(f -> f.getColumn() + "=?")
                .collect(Collectors.joining(", "));
    }

    private static String placeholders(int count) {
        return java.util.Collections.nCopies(count, "?").stream()
                .collect(Collectors.joining(", "));
    }

}
