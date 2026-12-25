package cn.iocoder.yudao.framework.datapermission.core.rule.dept;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.biz.system.permission.PermissionCommonApi;
import cn.iocoder.yudao.framework.common.biz.system.permission.dto.DeptDataPermissionRespDTO;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.datapermission.core.rule.DataPermissionRule;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.expression.operators.relational.ParenthesedExpressionList;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 基於部門的 {@link DataPermissionRule} 資料許可權規則實現
 *
 * 注意，使用 DeptDataPermissionRule 時，需要保證表中有 dept_id 部門編號的欄位，可自定義。
 *
 * 實際業務場景下，會存在一個經典的問題？當使用者修改部門時，冗餘的 dept_id 是否需要修改？
 * 1. 一般情況下，dept_id 不進行修改，則會導致使用者看不到之前的資料。【yudao-server 採用該方案】
 * 2. 部分情況下，希望該使用者還是能看到之前的資料，則有兩種方式解決：【需要你改造該 DeptDataPermissionRule 的實現程式碼】
 *  1）編寫洗資料的指令碼，將 dept_id 修改成新部門的編號；【建議】
 *      最終過濾條件是 WHERE dept_id = ?
 *  2）洗資料的話，可能涉及的資料量較大，也可以採用 user_id 進行過濾的方式，此時需要取得到 dept_id 對應的所有 user_id 使用者編號；
 *      最終過濾條件是 WHERE user_id IN (?, ?, ? ...)
 *  3）想要保證原 dept_id 和 user_id 都可以看的到，此時使用 dept_id 和 user_id 一起過濾；
 *      最終過濾條件是 WHERE dept_id = ? OR user_id IN (?, ?, ? ...)
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor
@Slf4j
public class DeptDataPermissionRule implements DataPermissionRule {

    /**
     * LoginUser 的 Context 快取 Key
     */
    protected static final String CONTEXT_KEY = DeptDataPermissionRule.class.getSimpleName();

    private static final String DEPT_COLUMN_NAME = "dept_id";
    private static final String USER_COLUMN_NAME = "user_id";

    private final PermissionCommonApi permissionApi;

    /**
     * 基於部門的表欄位配置
     * 一般情況下，每個表的部門編號欄位是 dept_id，透過該配置自定義。
     *
     * key：表名
     * value：欄位名
     */
    private final Map<String, String> deptColumns = new HashMap<>();
    /**
     * 基於使用者的表欄位配置
     * 一般情況下，每個表的本人編號欄位預設是 user_id，透過該配置自定義。
     *
     * key：表名
     * value：欄位名
     */
    private final Map<String, String> userColumns = new HashMap<>();
    /**
     * 所有表名，是 {@link #deptColumns} 和 {@link #userColumns} 的合集
     */
    private final Set<String> TABLE_NAMES = new HashSet<>();

    @Override
    public Set<String> getTableNames() {
        return TABLE_NAMES;
    }

    @Override
    public Expression getExpression(String tableName, Alias tableAlias) {
        // 只有有登陸使用者的情況下，才進行資料許可權的處理
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null) {
            return null;
        }
        // 只有管理員型別的使用者，才進行資料許可權的處理
        if (ObjUtil.notEqual(loginUser.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            return null;
        }

        // 獲得資料許可權
        DeptDataPermissionRespDTO deptDataPermission = loginUser.getContext(CONTEXT_KEY, DeptDataPermissionRespDTO.class);
        // 從上下文中拿不到，則呼叫邏輯進行取得
        if (deptDataPermission == null) {
            deptDataPermission = permissionApi.getDeptDataPermission(loginUser.getId());
            if (deptDataPermission == null) {
                log.error("[getExpression][LoginUser({}) 取得資料許可權為 null]", JsonUtils.toJsonString(loginUser));
                throw new NullPointerException(String.format("LoginUser(%d) Table(%s/%s) 未返回資料許可權",
                        loginUser.getId(), tableName, tableAlias.getName()));
            }
            // 新增到上下文中，避免重複計算
            loginUser.setContext(CONTEXT_KEY, deptDataPermission);
        }

        // 情況一，如果是 ALL 可檢視全部，則無需拼接條件
        if (deptDataPermission.getAll()) {
            return null;
        }

        // 情況二，即不能檢視部門，又不能檢視自己，則說明 100% 無許可權
        if (CollUtil.isEmpty(deptDataPermission.getDeptIds())
            && Boolean.FALSE.equals(deptDataPermission.getSelf())) {
            return new EqualsTo(null, null); // WHERE null = null，可以保證返回的資料為空
        }

        // 情況三，拼接 Dept 和 User 的條件，最後組合
        Expression deptExpression = buildDeptExpression(tableName,tableAlias, deptDataPermission.getDeptIds());
        Expression userExpression = buildUserExpression(tableName, tableAlias, deptDataPermission.getSelf(), loginUser.getId());
        if (deptExpression == null && userExpression == null) {
            // TODO 芋艿：獲得不到條件的時候，暫時不丟擲異常，而是不返回資料
            log.warn("[getExpression][LoginUser({}) Table({}/{}) DeptDataPermission({}) 構建的條件為空]",
                    JsonUtils.toJsonString(loginUser), tableName, tableAlias, JsonUtils.toJsonString(deptDataPermission));
//            throw new NullPointerException(String.format("LoginUser(%d) Table(%s/%s) 構建的條件為空",
//                    loginUser.getId(), tableName, tableAlias.getName()));
            return new EqualsTo(null, null); // WHERE null = null，可以保證返回的資料為空
        }
        if (deptExpression == null) {
            return userExpression;
        }
        if (userExpression == null) {
            return deptExpression;
        }
        // 目前，如果有指定部門 + 可檢視自己，採用 OR 條件。即，WHERE (dept_id IN ? OR user_id = ?)
        return new ParenthesedExpressionList(new OrExpression(deptExpression, userExpression));
    }

    /**
     * 構建按部門過濾的條件，即 dept_id IN (...)
     *
     * 表沒有配置部門欄位，或可檢視的部門為空時，返回 null，表示不從部門維度加條件。
     */
    private Expression buildDeptExpression(String tableName, Alias tableAlias, Set<Long> deptIds) {
        // 如果不存在配置，則無需作為條件
        String columnName = deptColumns.get(tableName);
        if (StrUtil.isEmpty(columnName)) {
            return null;
        }
        // 如果為空，則無條件
        if (CollUtil.isEmpty(deptIds)) {
            return null;
        }
        // 拼接條件
        return new InExpression(MyBatisUtils.buildColumn(tableName, tableAlias, columnName),
                // Parenthesis 的目的，是提供 (1,2,3) 的 () 左右括號
                new ParenthesedExpressionList(new ExpressionList<LongValue>(CollectionUtils.convertList(deptIds, LongValue::new))));
    }

    /**
     * 構建按本人過濾的條件，即 user_id = 目前使用者編號
     *
     * self 明確為 false，或表沒有配置使用者欄位時，返回 null，表示不從使用者維度加條件；self 為 null 時不視為 false，仍按使用者欄位拼接。
     */
    private Expression buildUserExpression(String tableName, Alias tableAlias, Boolean self, Long userId) {
        // 如果不檢視自己，則無需作為條件
        if (Boolean.FALSE.equals(self)) {
            return null;
        }
        String columnName = userColumns.get(tableName);
        if (StrUtil.isEmpty(columnName)) {
            return null;
        }
        // 拼接條件
        return new EqualsTo(MyBatisUtils.buildColumn(tableName, tableAlias, columnName), new LongValue(userId));
    }

    // ==================== 新增配置 ====================

    public void addDeptColumn(Class<? extends BaseDO> entityClass) {
        addDeptColumn(entityClass, DEPT_COLUMN_NAME);
    }

    public void addDeptColumn(Class<? extends BaseDO> entityClass, String columnName) {
        String tableName = TableInfoHelper.getTableInfo(entityClass).getTableName();
       addDeptColumn(tableName, columnName);
    }

    public void addDeptColumn(String tableName, String columnName) {
        deptColumns.put(tableName, columnName);
        TABLE_NAMES.add(tableName);
    }

    public void addUserColumn(Class<? extends BaseDO> entityClass) {
        addUserColumn(entityClass, USER_COLUMN_NAME);
    }

    public void addUserColumn(Class<? extends BaseDO> entityClass, String columnName) {
        String tableName = TableInfoHelper.getTableInfo(entityClass).getTableName();
        addUserColumn(tableName, columnName);
    }

    public void addUserColumn(String tableName, String columnName) {
        userColumns.put(tableName, columnName);
        TABLE_NAMES.add(tableName);
    }

}
