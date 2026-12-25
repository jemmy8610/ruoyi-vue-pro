package cn.iocoder.yudao.module.member.dal.dataobject.config;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 會員設定 DO
 *
 * @author QingX
 */
@TableName(value = "member_config", autoResultMap = true)
@KeySequence("member_config_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberConfigDO extends BaseDO {

    /**
     * 自增主鍵
     */
    @TableId
    private Long id;
    /**
     * 積分抵扣開關
     */
    private Boolean pointTradeDeductEnable;
    /**
     * 積分抵扣，單位：分
     *
     * 1 積分抵扣多少分
     */
    private Integer pointTradeDeductUnitPrice;
    /**
     * 積分抵扣最大值
     */
    private Integer pointTradeDeductMaxPrice;
    /**
     * 1 元贈送多少分
     */
    private Integer pointTradeGivePoint;

}
