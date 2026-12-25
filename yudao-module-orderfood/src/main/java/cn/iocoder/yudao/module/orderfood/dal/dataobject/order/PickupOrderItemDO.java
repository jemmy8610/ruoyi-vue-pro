package cn.iocoder.yudao.module.orderfood.dal.dataobject.order;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.math.BigDecimal;

/**
 * 自取訂單餐點明細 DO
 */
@TableName("orderfood_pickup_order_item")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PickupOrderItemDO extends BaseDO {

    /**
     * 明細編號
     */
    @TableId
    private Long id;
    /**
     * 自取訂單編號
     */
    private Long orderId;
    /**
     * 商品編號
     */
    private Long productId;
    /**
     * 商品名稱
     */
    private String productName;
    /**
     * 規格名稱
     */
    private String skuName;
    /**
     * 商品圖片
     */
    private String picUrl;
    /**
     * 商品單價
     */
    private BigDecimal price;
    /**
     * 購買數量
     */
    private Integer quantity;
    /**
     * 出餐狀態：0待出餐 1已出餐
     */
    private Integer serveStatus;

}
