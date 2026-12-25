package cn.iocoder.yudao.module.system.dal.dataobject.user;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 管理後台的使用者 DO
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_users", autoResultMap = true) // 由於 SQL Server 的 system_user 是關鍵字，所以使用 system_users
@KeySequence("system_users_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserDO extends TenantBaseDO {

    /**
     * 使用者ID
     */
    @TableId
    private Long id;
    /**
     * 使用者帳號
     */
    private String username;
    /**
     * 加密後的密碼
     *
     * 因為目前使用 {@link BCryptPasswordEncoder} 加密器，所以無需自己處理 salt 鹽
     */
    private String password;
    /**
     * 使用者暱稱
     */
    private String nickname;
    /**
     * 備註
     */
    private String remark;
    /**
     * 部門 ID
     */
    private Long deptId;
    /**
     * 崗位編號陣列
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private Set<Long> postIds;
    /**
     * 使用者信箱
     */
    private String email;
    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 使用者性別
     *
     * 列舉類 {@link SexEnum}
     */
    private Integer sex;
    /**
     * 使用者頭像
     */
    private String avatar;
    /**
     * 帳號狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 最後登入IP
     */
    private String loginIp;
    /**
     * 最後登入時間
     */
    private LocalDateTime loginDate;

}
