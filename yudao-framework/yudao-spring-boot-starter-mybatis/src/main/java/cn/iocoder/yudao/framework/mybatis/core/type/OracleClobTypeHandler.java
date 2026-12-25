package cn.iocoder.yudao.framework.mybatis.core.type;

import org.apache.ibatis.type.ClobTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.io.StringReader;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Oracle CLOB 引數的型別轉換器實現類
 *
 * 寫入時透過 {@link PreparedStatement#setClob(int, java.io.Reader)} 按 CLOB 繫結，讀取沿用 {@link ClobTypeHandler}。
 * 用於 Oracle JSON_TABLE 等需要傳入超長 JSON 字串的場景，避免 setString / setCharacterStream 繫結超長引數時報 ORA-01460。
 *
 * 使用時在 Oracle 的 SQL 引數上顯式指定 {@code typeHandler=cn.iocoder.yudao.framework.mybatis.core.type.OracleClobTypeHandler}。
 *
 * 注意：僅按引數使用，
 * 不要註冊為全域性的 String 型別轉換器，否則會影響其它資料庫及普通字串引數。
 *
 * @author 芋道原始碼
 */
public class OracleClobTypeHandler extends ClobTypeHandler {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType) throws SQLException {
        // Reader 由驅動在語句執行時讀取，此處不關閉
        ps.setClob(i, new StringReader(parameter));
    }

}
