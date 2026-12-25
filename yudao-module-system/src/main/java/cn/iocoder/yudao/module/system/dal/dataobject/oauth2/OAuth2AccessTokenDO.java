package cn.iocoder.yudao.module.system.dal.dataobject.oauth2;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OAuth2 訪問權杖 DO
 *
 * 如下欄位，暫時未使用，暫時不支援：
 * user_name、authentication（使用者資訊）
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_oauth2_access_token", autoResultMap = true)
@KeySequence("system_oauth2_access_token_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
public class OAuth2AccessTokenDO extends TenantBaseDO {

    /**
     * 編號，資料庫遞增
     */
    @TableId
    private Long id;
    /**
     * 訪問權杖
     */
    private String accessToken;
    /**
     * 重新整理權杖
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
     * 使用者資訊
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private Map<String, String> userInfo;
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
