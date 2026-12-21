package cn.iocoder.yudao.module.system.dal.dataobject.oauth2;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.enums.oauth2.OAuth2GrantTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.Data;

import java.util.List;

/**
 * OAuth2 客戶端 DO
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_oauth2_client", autoResultMap = true)
@KeySequence("system_oauth2_client_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class OAuth2ClientDO extends BaseDO {

    /**
     * 編號，資料庫自增
     *
     * 由於 SQL Server 在儲存 String 主鍵有點問題，所以暫時使用 Long 型別
     */
    @TableId
    private Long id;
    /**
     * 客戶端編號
     */
    private String clientId;
    /**
     * 客戶端金鑰
     */
    private String secret;
    /**
     * 應用名
     */
    private String name;
    /**
     * 應用圖示
     */
    private String logo;
    /**
     * 應用描述
     */
    private String description;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 訪問令牌的有效期
     */
    private Integer accessTokenValiditySeconds;
    /**
     * 重新整理令牌的有效期
     */
    private Integer refreshTokenValiditySeconds;
    /**
     * 可重定向的 URI 地址
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> redirectUris;
    /**
     * 授權型別（模式）
     *
     * 列舉 {@link OAuth2GrantTypeEnum}
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> authorizedGrantTypes;
    /**
     * 授權範圍
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> scopes;
    /**
     * 自動授權的 Scope
     *
     * code 授權時，如果 scope 在這個範圍內，則自動透過
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> autoApproveScopes;
    /**
     * 許可權
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> authorities;
    /**
     * 資源
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> resourceIds;
    /**
     * 附加資訊，JSON 格式
     */
    private String additionalInformation;

}
