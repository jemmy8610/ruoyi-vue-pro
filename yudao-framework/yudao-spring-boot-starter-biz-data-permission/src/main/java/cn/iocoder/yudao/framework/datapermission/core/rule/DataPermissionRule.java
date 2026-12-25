package cn.iocoder.yudao.framework.datapermission.core.rule;

import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.expression.Expression;

import java.util.Set;

/**
 * 資料許可權規則介面
 * 透過實現介面，自定義資料規則。例如說，
 *
 * @author 芋道原始碼
 */
public interface DataPermissionRule {

    /**
     * 返回需要生效的表名陣列
     * 為什麼需要該方法？Data Permission 陣列基於 SQL 重寫，透過 Where 返回只有許可權的資料
     *
     * 如果需要基於實體名獲得表名，可呼叫 {@link TableInfoHelper#getTableInfo(Class)} 獲得
     *
     * @return 表名陣列
     */
    Set<String> getTableNames();

    /**
     * 根據表名和別名，生成對應的 WHERE / OR 過濾條件
     *
     * @param tableName 表名
     * @param tableAlias 別名，可能為空
     * @return 過濾條件 Expression 表示式
     */
    Expression getExpression(String tableName, Alias tableAlias);

}
