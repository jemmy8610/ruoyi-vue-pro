package cn.iocoder.yudao.module.orderfood.service.order;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.*;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 自取訂單 Service 介面
 */
public interface PickupOrderService {

    /**
     * 取得自取訂單分頁
     */
    PageResult<PickupOrderRespVO> getOrderPage(PickupOrderPageReqVO reqVO);

    /**
     * 取得自取訂單即時概況統計
     */
    PickupOrderSummaryRespVO getOrderSummary(PickupOrderSummaryReqVO reqVO);

    /**
     * 取得自取訂單詳情（含餐點明細與操作紀錄）
     */
    PickupOrderRespVO getOrderDetail(Long id);

    /**
     * 取得自取訂單操作紀錄列表
     */
    List<PickupOrderLogVO> getOrderLogs(Long orderId);

    /**
     * 單品出餐（標記餐點明細為已出餐，不改變整單狀態）
     */
    void serveOrderItem(Long itemId);

    /**
     * 完成出單（備餐中 -> 待取餐，全部餐點標記為已出餐）
     */
    void completePrepare(Long id);

    /**
     * 核銷取餐（待取餐 -> 已完成）
     */
    void completePickup(Long id);

    /**
     * 確認退款（退款中 -> 已退款）
     */
    void confirmRefund(Long id);

    /**
     * 修改訂單備註
     */
    void updateOrderRemark(@Valid PickupOrderRemarkReqVO reqVO);

    /**
     * 刪除自取訂單
     */
    void deleteOrder(Long id);

}
