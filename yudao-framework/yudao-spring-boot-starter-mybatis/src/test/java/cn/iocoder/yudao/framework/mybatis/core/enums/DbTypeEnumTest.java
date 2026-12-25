package cn.iocoder.yudao.framework.mybatis.core.enums;

import com.baomidou.mybatisplus.annotation.DbType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link DbTypeEnum} 的單元測試
 *
 * @author 芋道原始碼
 */
public class DbTypeEnumTest {

    @Test
    public void testFind() {
        // 華為 GaussDB 原生驅動（jdbc:gaussdb:）返回的 ProductName
        assertEquals(DbType.GAUSS_DB, DbTypeEnum.find("GaussDB"));
        // org.opengauss 的 openGauss JDBC 驅動（jdbc:opengauss:）連線 MogDB 時返回的 ProductName
        assertEquals(DbType.OPENGAUSS, DbTypeEnum.find("openGauss"));
        // io.mogdb 的 openGauss JDBC 驅動連線 MogDB 時，返回的 ProductName 與 PostgreSQL 相同
        assertEquals(DbType.POSTGRE_SQL, DbTypeEnum.find("PostgreSQL"));
        assertEquals(DbType.KINGBASE_ES, DbTypeEnum.find("KingbaseES"));
        // 神通 JDBC 驅動（jdbc:oscar:）返回的 ProductName
        assertEquals(DbType.OSCAR, DbTypeEnum.find("OSCAR"));
        // MariaDB Connector/J 3.x（jdbc:mariadb:）返回的 ProductName
        assertEquals(DbType.MARIADB, DbTypeEnum.find("MariaDB"));
        assertNull(DbTypeEnum.find(""));
        assertNull(DbTypeEnum.find(null));
    }

    @Test
    public void testFind_unregistered() {
        // 未登記的產品名返回 null，而不是 NPE，由呼叫方給出明確的處理
        assertNull(DbTypeEnum.find("HighGo"));
        assertNull(DbTypeEnum.find("SQLite"));
    }

    @Test
    public void testGetFindInSetTemplate_mariaDB() {
        // MariaDB 與 MySQL 使用相同的 FIND_IN_SET 範本，不再因未登記而丟擲異常
        assertEquals(DbTypeEnum.getFindInSetTemplate(DbType.MYSQL), DbTypeEnum.getFindInSetTemplate(DbType.MARIADB));
        assertEquals("FIND_IN_SET(#{value}, #{column}) <> 0", DbTypeEnum.getFindInSetTemplate(DbType.MARIADB));
    }

    @Test
    public void testGetFindInSetTemplate_postgreSQLCompatible() {
        // GaussDB、openGauss（PG 相容模式）與 PostgreSQL 使用相同的 POSITION 範本
        assertEquals(DbTypeEnum.getFindInSetTemplate(DbType.POSTGRE_SQL), DbTypeEnum.getFindInSetTemplate(DbType.GAUSS_DB));
        assertEquals(DbTypeEnum.getFindInSetTemplate(DbType.POSTGRE_SQL), DbTypeEnum.getFindInSetTemplate(DbType.OPENGAUSS));
    }

    @Test
    public void testGetFindInSetTemplate_oscar() {
        // 神通的 CAST(... AS VARCHAR) 不指定長度時為 VARCHAR(1)，所以不使用 CAST
        assertEquals("POSITION(',' || #{value} || ',' IN ',' || #{column} || ',') > 0",
                DbTypeEnum.getFindInSetTemplate(DbType.OSCAR));
    }

}
