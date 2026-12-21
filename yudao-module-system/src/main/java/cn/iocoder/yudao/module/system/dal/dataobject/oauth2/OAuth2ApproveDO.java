package cn.iocoder.yudao.module.system.dal.dataobject.oauth2;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * OAuth2 批准 DO
 *
 * 使用者在 sso.vue 介面時，記錄接受的 scope 列表
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_oauth2_approve", autoResultMap = true)
@KeySequence("system_oauth2_approve_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
public class OAuth2ApproveDO extends BaseDO {

    /**
     * 編號，資料庫自增
     */
    @TableId
    private Long id;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;
    /**
     * 客戶端編號
     *
     * 關聯 {@link OAuth2ClientDO#getId()}
     */
    private String clientId;
    /**
     * 授權範圍
     */
    private String scope;
    /**
     * 是否接受
     *
     * true - 接受
     * false - 拒絕
     */
    private Boolean approved;
    /**
     * 過期時間
     */
    private LocalDateTime expiresTime;

}
