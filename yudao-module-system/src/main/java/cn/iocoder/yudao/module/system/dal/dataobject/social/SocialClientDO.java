package cn.iocoder.yudao.module.system.dal.dataobject.social;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;
import me.zhyd.oauth.config.AuthConfig;

/**
 * 社交客戶端 DO
 *
 * 對應 {@link AuthConfig} 配置，滿足不同租戶，有自己的客戶端配置，實現社交（三方）登入
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_social_client", autoResultMap = true)
@KeySequence("system_social_client_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocialClientDO extends TenantBaseDO {

    /**
     * 編號，自增
     */
    @TableId
    private Long id;
    /**
     * 應用名
     */
    private String name;
    /**
     * 社交型別
     *
     * 列舉 {@link SocialTypeEnum}
     */
    private Integer socialType;
    /**
     * 使用者型別
     *
     * 目的：不同使用者型別，對應不同的小程式，需要自己的配置
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

    /**
     * 客戶端 id
     */
    private String clientId;
    /**
     * 客戶端 Secret
     */
    private String clientSecret;

    /**
     * 代理編號
     *
     * 目前只有部分“社交型別”在使用：
     * 1. 企業微信：對應授權方的網頁應用 ID
     */
    private String agentId;

    /**
     * publicKey 公鑰
     *
     * 目前只有部分“社交型別”在使用：
     * 1. 支付寶：支付寶公鑰
     */
    private String publicKey;

}
