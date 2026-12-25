package cn.iocoder.yudao.framework.mybatis.core.enums;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.annotation.DbType;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 針對 MyBatis Plus 的 {@link DbType} 增強，補充更多資訊
 */
@Getter
@AllArgsConstructor
public enum DbTypeEnum {

    /**
     * H2
     */
    H2(DbType.H2, "H2", "POSITION(',' || CAST(#{value} AS VARCHAR) || ',' IN ',' || #{column} || ',') > 0"),

    /**
     * MySQL
     */
    MY_SQL(DbType.MYSQL, "MySQL", "FIND_IN_SET(#{value}, #{column}) <> 0"),

    /**
     * MariaDB
     *
     * MariaDB Connector/J 3.x（jdbc:mariadb:）使用的 ProductName 為 MariaDB；使用 MySQL 驅動連線時為 MySQL，按 {@link #MY_SQL} 處理
     */
    MARIA_DB(DbType.MARIADB, "MariaDB", "FIND_IN_SET(#{value}, #{column}) <> 0"),

    /**
     * Oracle
     */
    ORACLE(DbType.ORACLE, "Oracle", "INSTR(',' || #{column} || ',', ',' || #{value} || ',') > 0"),

    /**
     * PostgreSQL
     *
     * 華為 openGauss（PostgreSQL JDBC 驅動）、MogDB（io.mogdb 的 openGauss JDBC 驅動）使用 ProductName 與 PostgreSQL 相同
     */
    POSTGRE_SQL(DbType.POSTGRE_SQL, "PostgreSQL", "POSITION(',' || CAST(#{value} AS VARCHAR) || ',' IN ',' || #{column} || ',') > 0"),

    /**
     * SQL Server
     */
    SQL_SERVER(DbType.SQL_SERVER, "Microsoft SQL Server", "CHARINDEX(',' + CAST(#{value} AS varchar(255)) + ',', ',' + #{column} + ',') > 0"),
    /**
     * SQL Server 2005
     */
    SQL_SERVER2005(DbType.SQL_SERVER2005, "Microsoft SQL Server 2005", "CHARINDEX(',' + CAST(#{value} AS varchar(255)) + ',', ',' + #{column} + ',') > 0"),

    /**
     * 達夢
     */
    DM(DbType.DM, "DM DBMS", "FIND_IN_SET(#{value}, #{column}) <> 0"),

    /**
     * 人大金倉
     */
    KINGBASE_ES(DbType.KINGBASE_ES, "KingbaseES", "POSITION(',' || CAST(#{value} AS VARCHAR) || ',' IN ',' || #{column} || ',') > 0"),

    /**
     * OceanBase
     */
    OCEAN_BASE(DbType.OCEAN_BASE, "OceanBase", "FIND_IN_SET(#{value}, #{column}) <> 0"),

    /**
     * 華為 GaussDB
     *
     * 原生驅動（jdbc:gaussdb:）使用的 ProductName 為 GaussDB，需要使用 PG 相容模式（DBCOMPATIBILITY = 'PG'）建立的資料庫
     */
    GAUSS_DB(DbType.GAUSS_DB, "GaussDB", "POSITION(',' || CAST(#{value} AS VARCHAR) || ',' IN ',' || #{column} || ',') > 0"),

    /**
     * openGauss
     *
     * org.opengauss 的 openGauss JDBC 驅動（jdbc:opengauss:）使用的 ProductName 為 openGauss，連線 MogDB 時也是如此；
     * 需要使用 PG 相容模式（DBCOMPATIBILITY = 'PG'）建立的資料庫
     */
    OPENGAUSS(DbType.OPENGAUSS, "openGauss", "POSITION(',' || CAST(#{value} AS VARCHAR) || ',' IN ',' || #{column} || ',') > 0"),

    /**
     * 神通
     *
     * 沒有 FIND_IN_SET 函式；CAST(... AS VARCHAR) 不指定長度時為 VARCHAR(1)，所以不使用 CAST
     */
    OSCAR(DbType.OSCAR, "OSCAR", "POSITION(',' || #{value} || ',' IN ',' || #{column} || ',') > 0")

    ;

    public static final Map<String, DbTypeEnum> MAP_BY_NAME = Arrays.stream(values())
            .collect(Collectors.toMap(DbTypeEnum::getProductName, Function.identity()));

    public static final Map<DbType, DbTypeEnum> MAP_BY_MP = Arrays.stream(values())
            .collect(Collectors.toMap(DbTypeEnum::getMpDbType, Function.identity()));

    /**
     * MyBatis Plus 型別
     */
    private final DbType mpDbType;
    /**
     * 資料庫產品名
     */
    private final String productName;
    /**
     * SQL FIND_IN_SET 範本
     */
    private final String findInSetTemplate;

    /**
     * 根據資料庫產品名獲得 MyBatis Plus 型別
     *
     * @param databaseProductName 資料庫產品名
     * @return MyBatis Plus 型別；產品名為空或未登記時返回 null
     */
    public static DbType find(String databaseProductName) {
        if (StrUtil.isBlank(databaseProductName)) {
            return null;
        }
        return Optional.ofNullable(MAP_BY_NAME.get(databaseProductName))
                .map(DbTypeEnum::getMpDbType)
                .orElse(null);
    }

    public static String getFindInSetTemplate(DbType dbType) {
        return Optional.ofNullable(MAP_BY_MP.get(dbType))
                .map(DbTypeEnum::getFindInSetTemplate)
                .filter(StrUtil::isNotBlank)
                .orElseThrow(() -> new IllegalArgumentException("FIND_IN_SET not supported"));
    }
}
