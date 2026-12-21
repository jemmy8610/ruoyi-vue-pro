package cn.iocoder.yudao.module.system.dal.dataobject.social;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 社交使用者的繫結
 * 即 {@link SocialUserDO} 與 UserDO 的關聯表
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_social_user_bind", autoResultMap = true)
@KeySequence("system_social_user_bind_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocialUserBindDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 關聯的使用者編號
     *
     * 關聯 UserDO 的編號
     */
    private Long userId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;

    /**
     * 社交平臺的使用者編號
     *
     * 關聯 {@link SocialUserDO#getId()}
     */
    private Long socialUserId;
    /**
     * 社交平臺的型別
     *
     * 冗餘 {@link SocialUserDO#getType()}
     */
    private Integer socialType;

}
