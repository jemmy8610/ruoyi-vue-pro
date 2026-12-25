package cn.iocoder.yudao.framework.mybatis.core.type;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Boolean 的型別轉換器實現類，對應資料庫的整數型別（tinyint、smallint、int2、number 等）
 *
 * 寫入時 true 存 1、false 存 0；讀取時非 0 為 true、0 為 false、NULL 為 null。
 * 用於資料庫列是整數、而 Java 欄位是 Boolean 的場景，避免 PostgreSQL 等資料庫不允許 boolean 與整數隱式轉換。
 *
 * 使用時在欄位上配置 {@code @TableField(typeHandler = IntegerBooleanTypeHandler.class)}，
 * 並在實體上開啟 {@code @TableName(autoResultMap = true)}，使查詢結果也使用該轉換器。
 * 自定義 SQL 或 Wrapper 的獨立引數需顯式指定此轉換器。
 *
 * 注意：僅按欄位使用，
 * 不要註冊為全域性的 Boolean 型別轉換器，否則會影響真正的 boolean / bit 列。
 *
 * @author 芋道原始碼
 */
public class IntegerBooleanTypeHandler extends BaseTypeHandler<Boolean> {

    @Override
    public void setParameter(PreparedStatement ps, int i, Boolean parameter, JdbcType jdbcType) throws SQLException {
        if (parameter == null) {
            // 未顯式指定 jdbcType 時，按整數型別寫入 NULL，避免 JdbcType.OTHER 在部分驅動上無法推斷型別
            ps.setNull(i, jdbcType == null || jdbcType == JdbcType.OTHER ? Types.INTEGER : jdbcType.TYPE_CODE);
            return;
        }
        setNonNullParameter(ps, i, parameter, jdbcType);
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, Boolean parameter, JdbcType jdbcType) throws SQLException {
        ps.setInt(i, parameter ? 1 : 0);
    }

    @Override
    public Boolean getNullableResult(ResultSet rs, String columnName) throws SQLException {
        int value = rs.getInt(columnName);
        return rs.wasNull() ? null : value != 0;
    }

    @Override
    public Boolean getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        int value = rs.getInt(columnIndex);
        return rs.wasNull() ? null : value != 0;
    }

    @Override
    public Boolean getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        int value = cs.getInt(columnIndex);
        return cs.wasNull() ? null : value != 0;
    }

}
