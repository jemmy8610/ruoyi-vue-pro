package cn.iocoder.yudao.module.orderfood.dal.dataobject.order;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 自取訂單 DO
 */
@TableName("orderfood_pickup_order")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PickupOrderDO extends BaseDO {

    /**
     * 訂單編號
     */
    @TableId
    private Long id;
    /**
     * 訂單號
     */
    private String orderNo;
    /**
     * 取餐號
     */
    private String pickupCode;
    /**
     * 門店名稱
     */
    private String storeName;
    /**
     * 買家使用者編號
     */
    private Long userId;
    /**
     * 買家暱稱
     */
    private String userNickname;
    /**
     * 買家電話
     */
    private String userMobile;
    /**
     * 訪客識別碼
     */
    private String guestToken;
    /**
     * 商品總價
     */
    private BigDecimal totalPrice;
    /**
     * 優惠券金額
     */
    private BigDecimal couponPrice;
    /**
     * 積分折抵金額
     */
    private BigDecimal pointPrice;
    /**
     * 會員折扣金額
     */
    private BigDecimal vipPrice;
    /**
     * 實際支付金額
     */
    private BigDecimal payPrice;
    /**
     * 退款金額
     */
    private BigDecimal refundPrice;
    /**
     * 支付方式：1微信支付 2支付寶支付 3餘額支付 4現金支付
     */
    private Integer payType;
    /**
     * 支付狀態：0未付款 1已支付
     */
    private Integer payStatus;
    /**
     * 支付時間
     */
    private LocalDateTime payTime;
    /**
     * 支付流水號
     */
    private String paySerialNo;
    /**
     * 預約取餐時間
     */
    private LocalDateTime pickupTime;
    /**
     * 訂單狀態：0未支付 10備餐中 20待取餐 30已完成 40退款中 50已退款 60已取消
     */
    private Integer status;
    /**
     * 訂單備註
     */
    private String remark;
    /**
     * 桌號編號（堂食／掃碼點餐時關聯）
     */
    private Long deskId;
    /**
     * 桌號快照
     */
    private String deskNumber;
    /**
     * 樓層名稱快照（避免日後更換樓層影響歷史訂單報表）
     */
    private String floorName;

}
