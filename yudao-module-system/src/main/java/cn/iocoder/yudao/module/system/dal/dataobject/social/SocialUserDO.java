package cn.iocoder.yudao.module.system.dal.dataobject.social;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 社交（三方）使用者
 *
 * @author weir
 */
@TableName(value = "system_social_user", autoResultMap = true)
@KeySequence("system_social_user_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocialUserDO extends BaseDO {

    /**
     * 自增主鍵
     */
    @TableId
    private Long id;
    /**
     * 社交平台的型別
     *
     * 列舉 {@link SocialTypeEnum}
     */
    private Integer type;

    /**
     * 社交 openid
     */
    private String openid;
    /**
     * 社交 token
     */
    private String token;
    /**
     * 原始 Token 資料，一般是 JSON 格式
     */
    private String rawTokenInfo;

    /**
     * 使用者暱稱
     */
    private String nickname;
    /**
     * 使用者頭像
     */
    private String avatar;
    /**
     * 原始使用者資料，一般是 JSON 格式
     */
    private String rawUserInfo;

    /**
     * 最後一次的認證 code
     */
    private String code;
    /**
     * 最後一次的認證 state
     */
    private String state;

}


