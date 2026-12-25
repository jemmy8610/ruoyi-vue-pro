package cn.iocoder.yudao.module.orderfood.service.order;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderSummaryReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderSummaryRespVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderItemDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderLogDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderItemMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderLogMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.PICKUP_ORDER_STATUS_ERROR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link PickupOrderServiceImpl} 單元測試
 */
class PickupOrderServiceImplTest extends BaseMockitoUnitTest {

    @InjectMocks
    private PickupOrderServiceImpl pickupOrderService;

    @Mock
    private PickupOrderMapper pickupOrderMapper;
    @Mock
    private PickupOrderItemMapper pickupOrderItemMapper;
    @Mock
    private PickupOrderLogMapper pickupOrderLogMapper;

    @Test
    void testGetOrderSummary() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("total_turnover", new BigDecimal("700.00"));
        row.put("refund_amount", new BigDecimal("135.00"));
        row.put("valid_order_count", 3L);
        when(pickupOrderMapper.selectOrderSummary(any())).thenReturn(row);

        PickupOrderSummaryRespVO resp = pickupOrderService.getOrderSummary(new PickupOrderSummaryReqVO());

        assertEquals(new BigDecimal("700.00"), resp.getTotalTurnover());
        assertEquals(new BigDecimal("135.00"), resp.getRefundAmount());
        assertEquals(new BigDecimal("565.00"), resp.getEstimatedIncome());
        assertEquals(3L, resp.getValidOrderCount());
    }

    @Test
    void testServeOrderItem_rejectNonPreparingOrder() {
        when(pickupOrderItemMapper.selectById(10L)).thenReturn(
                PickupOrderItemDO.builder().id(10L).orderId(1L).serveStatus(0).build());
        when(pickupOrderMapper.selectById(1L)).thenReturn(
                PickupOrderDO.builder().id(1L).status(PickupOrderServiceImpl.STATUS_REFUNDED).build());

        assertServiceException(() -> pickupOrderService.serveOrderItem(10L), PICKUP_ORDER_STATUS_ERROR);
        verify(pickupOrderItemMapper, never()).updateById(any(PickupOrderItemDO.class));
    }

    @Test
    void testCompletePrepare_concurrentStatusConflict() {
        when(pickupOrderMapper.selectById(1L)).thenReturn(
                PickupOrderDO.builder().id(1L).status(PickupOrderServiceImpl.STATUS_PREPARING).build());
        when(pickupOrderMapper.updateByIdAndStatus(eq(1L), eq(PickupOrderServiceImpl.STATUS_PREPARING), any()))
                .thenReturn(0);

        assertServiceException(() -> pickupOrderService.completePrepare(1L), PICKUP_ORDER_STATUS_ERROR);
        verify(pickupOrderItemMapper, never()).updateServeStatusByOrderId(any(), any());
        verify(pickupOrderLogMapper, never()).insert(any(PickupOrderLogDO.class));
    }

    @Test
    void testCompletePickup_wrongStatusAndSuccess() {
        when(pickupOrderMapper.selectById(2L)).thenReturn(
                PickupOrderDO.builder().id(2L).status(PickupOrderServiceImpl.STATUS_PREPARING).build());
        assertServiceException(() -> pickupOrderService.completePickup(2L), PICKUP_ORDER_STATUS_ERROR);

        when(pickupOrderMapper.selectById(3L)).thenReturn(
                PickupOrderDO.builder().id(3L).status(PickupOrderServiceImpl.STATUS_WAIT_PICKUP).build());
        when(pickupOrderMapper.updateByIdAndStatus(eq(3L), eq(PickupOrderServiceImpl.STATUS_WAIT_PICKUP), any()))
                .thenReturn(1);
        pickupOrderService.completePickup(3L);
        verify(pickupOrderLogMapper, times(1)).insert(any(PickupOrderLogDO.class));
    }

    @Test
    void testConfirmRefund_wrongStatusAndSuccess() {
        when(pickupOrderMapper.selectById(4L)).thenReturn(
                PickupOrderDO.builder().id(4L).status(PickupOrderServiceImpl.STATUS_COMPLETED).build());
        assertServiceException(() -> pickupOrderService.confirmRefund(4L), PICKUP_ORDER_STATUS_ERROR);

        when(pickupOrderMapper.selectById(5L)).thenReturn(
                PickupOrderDO.builder().id(5L).status(PickupOrderServiceImpl.STATUS_REFUNDING)
                        .payPrice(new BigDecimal("135.00")).build());
        when(pickupOrderMapper.updateByIdAndStatus(eq(5L), eq(PickupOrderServiceImpl.STATUS_REFUNDING), any()))
                .thenReturn(1);
        pickupOrderService.confirmRefund(5L);
        verify(pickupOrderLogMapper, times(1)).insert(any(PickupOrderLogDO.class));
    }

    @Test
    void testDeleteOrder_onlyUnpaidAllowed() {
        when(pickupOrderMapper.selectById(6L)).thenReturn(
                PickupOrderDO.builder().id(6L).status(PickupOrderServiceImpl.STATUS_PREPARING).build());
        assertServiceException(() -> pickupOrderService.deleteOrder(6L), PICKUP_ORDER_STATUS_ERROR);
        verify(pickupOrderMapper, never()).deleteById(6L);

        when(pickupOrderMapper.selectById(7L)).thenReturn(
                PickupOrderDO.builder().id(7L).status(PickupOrderServiceImpl.STATUS_UNPAID).build());
        pickupOrderService.deleteOrder(7L);
        verify(pickupOrderMapper, times(1)).deleteById(7L);
        verify(pickupOrderLogMapper, times(1)).insert(any(PickupOrderLogDO.class));
    }

}
