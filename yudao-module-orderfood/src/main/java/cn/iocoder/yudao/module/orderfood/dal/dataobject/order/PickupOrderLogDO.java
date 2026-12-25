package cn.iocoder.yudao.module.orderfood.dal.dataobject.order;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 自取訂單操作紀錄 DO
 */
@TableName("orderfood_pickup_order_log")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PickupOrderLogDO extends BaseDO {

    /**
     * 紀錄編號
     */
    @TableId
    private Long id;
    /**
     * 自取訂單編號
     */
    private Long orderId;
    /**
     * 操作內容
     */
    private String content;
    /**
     * 操作人
     */
    private String operator;

}
