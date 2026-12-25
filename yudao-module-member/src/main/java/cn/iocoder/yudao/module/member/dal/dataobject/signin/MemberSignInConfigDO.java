package cn.iocoder.yudao.module.member.dal.dataobject.signin;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 簽到規則 DO
 *
 * @author QingX
 */
@TableName("member_sign_in_config")
@KeySequence("member_sign_in_config_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberSignInConfigDO extends BaseDO {

    /**
     * 規則自增主鍵
     */
    @TableId
    private Long id;
    /**
     * 簽到第 x 天
     */
    private Integer day;
    /**
     * 獎勵積分
     */
    private Integer point;
    /**
     * 獎勵經驗
     */
    private Integer experience;

    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
