package cn.iocoder.yudao.module.system.dal.dataobject.permission;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import cn.iocoder.yudao.module.system.enums.permission.DataScopeEnum;
import cn.iocoder.yudao.module.system.enums.permission.RoleTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.Data;

import java.util.Set;

/**
 * 角色 DO
 *
 * @author ruoyi
 */
@TableName(value = "system_role", autoResultMap = true)
@KeySequence("system_role_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
public class RoleDO extends TenantBaseDO {

    /**
     * 角色ID
     */
    @TableId
    private Long id;
    /**
     * 角色名稱
     */
    private String name;
    /**
     * 角色標識
     *
     * 列舉
     */
    private String code;
    /**
     * 角色排序
     */
    private Integer sort;
    /**
     * 角色狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 角色型別
     *
     * 列舉 {@link RoleTypeEnum}
     */
    private Integer type;
    /**
     * 備註
     */
    private String remark;

    /**
     * 資料範圍
     *
     * 列舉 {@link DataScopeEnum}
     */
    private Integer dataScope;
    /**
     * 資料範圍(指定部門陣列)
     *
     * 適用於 {@link #dataScope} 的值為 {@link DataScopeEnum#DEPT_CUSTOM} 時
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private Set<Long> dataScopeDeptIds;

}
