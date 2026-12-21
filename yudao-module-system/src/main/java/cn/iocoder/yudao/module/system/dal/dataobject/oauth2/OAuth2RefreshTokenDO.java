package cn.iocoder.yudao.module.system.dal.dataobject.oauth2;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * OAuth2 重新整理令牌
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_oauth2_refresh_token", autoResultMap = true)
// 由於 Oracle 的 SEQ 的名字長度有限制，所以就先用 system_oauth2_access_token_seq 吧，反正也沒啥問題
@KeySequence("system_oauth2_access_token_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
public class OAuth2RefreshTokenDO extends TenantBaseDO {

    /**
     * 編號，資料庫字典
     */
    private Long id;
    /**
     * 重新整理令牌
     */
    private String refreshToken;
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
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> scopes;
    /**
     * 過期時間
     */
    private LocalDateTime expiresTime;

}
