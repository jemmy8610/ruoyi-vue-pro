package cn.iocoder.yudao.module.system.dal.dataobject.tenant;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.mybatis.core.type.StringListTypeHandler;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 租戶 DO
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_tenant", autoResultMap = true)
@KeySequence("system_tenant_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@TenantIgnore
public class TenantDO extends BaseDO {

    /**
     * 套餐編號 - 系統
     */
    public static final Long PACKAGE_ID_SYSTEM = 0L;

    /**
     * 租戶編號，自增
     */
    private Long id;
    /**
     * 租戶名，唯一
     */
    private String name;
    /**
     * 聯絡人的使用者編號
     *
     * 關聯 {@link AdminUserDO#getId()}
     */
    private Long contactUserId;
    /**
     * 聯絡人
     */
    private String contactName;
    /**
     * 聯絡手機
     */
    private String contactMobile;
    /**
     * 租戶狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 繫結域名列表
     *
     * 1. 考慮到對微信小程式的相容，也允許傳遞 appid
     * 2. 為什麼是陣列，考慮到管理後台、會員前台都有獨立的域名，又或者多個管理後台
     */
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> websites;
    /**
     * 租戶套餐編號
     *
     * 關聯 {@link TenantPackageDO#getId()}
     * 特殊邏輯：系統內建租戶，不使用套餐，暫時使用 {@link #PACKAGE_ID_SYSTEM} 標識
     */
    private Long packageId;
    /**
     * 過期時間
     */
    private LocalDateTime expireTime;
    /**
     * 帳號數量
     */
    private Integer accountCount;

}
