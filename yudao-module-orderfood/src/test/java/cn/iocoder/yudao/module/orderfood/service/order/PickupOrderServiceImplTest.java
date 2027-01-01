package cn.iocoder.yudao.module.orderfood.service.order;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderSummaryReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderSummaryRespVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderCreateReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderItemDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderLogDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.product.ProductDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskFloorMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderItemMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderLogMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.product.ProductMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link PickupOrderServiceImpl} 單元測試
 */
class PickupOrderServiceImplTest extends BaseMockitoUnitTest {

    private static final String VALID_GUEST_TOKEN = "0123456789abcdef0123456789abcdef";

    @InjectMocks
    private PickupOrderServiceImpl pickupOrderService;

    @Mock
    private PickupOrderMapper pickupOrderMapper;
    @Mock
    private PickupOrderItemMapper pickupOrderItemMapper;
    @Mock
    private PickupOrderLogMapper pickupOrderLogMapper;
    @Mock
    private ProductMapper productMapper;
    @Mock
    private DeskMapper deskMapper;
    @Mock
    private DeskFloorMapper deskFloorMapper;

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
    void testCompletePickup_wrongStatusAndCashPaymentUpdate() {
        when(pickupOrderMapper.selectById(2L)).thenReturn(
                PickupOrderDO.builder().id(2L).status(PickupOrderServiceImpl.STATUS_PREPARING).build());
        assertServiceException(() -> pickupOrderService.completePickup(2L), PICKUP_ORDER_STATUS_ERROR);

        when(pickupOrderMapper.selectById(3L)).thenReturn(
                PickupOrderDO.builder().id(3L)
                        .status(PickupOrderServiceImpl.STATUS_WAIT_PICKUP)
                        .payType(PickupOrderServiceImpl.PAY_TYPE_CASH)
                        .payStatus(PickupOrderServiceImpl.PAY_STATUS_UNPAID)
                        .build());
        when(pickupOrderMapper.updateByIdAndStatus(eq(3L), eq(PickupOrderServiceImpl.STATUS_WAIT_PICKUP), any()))
                .thenReturn(1);
        pickupOrderService.completePickup(3L);

        ArgumentCaptor<PickupOrderDO> captor = ArgumentCaptor.forClass(PickupOrderDO.class);
        verify(pickupOrderMapper).updateByIdAndStatus(eq(3L), eq(PickupOrderServiceImpl.STATUS_WAIT_PICKUP), captor.capture());
        assertEquals(PickupOrderServiceImpl.STATUS_COMPLETED, captor.getValue().getStatus());
        assertEquals(PickupOrderServiceImpl.PAY_STATUS_PAID, captor.getValue().getPayStatus());
        assertNotNull(captor.getValue().getPayTime());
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
    void testDeleteOrder_onlyUnpaidAndConditionalDelete() {
        when(pickupOrderMapper.selectById(6L)).thenReturn(
                PickupOrderDO.builder().id(6L).status(PickupOrderServiceImpl.STATUS_PREPARING).build());
        assertServiceException(() -> pickupOrderService.deleteOrder(6L), PICKUP_ORDER_STATUS_ERROR);
        verify(pickupOrderMapper, never()).deleteByIdAndStatus(eq(6L), any());

        // 併發狀態變更導致條件刪除影響 0 筆
        when(pickupOrderMapper.selectById(8L)).thenReturn(
                PickupOrderDO.builder().id(8L).status(PickupOrderServiceImpl.STATUS_UNPAID).build());
        when(pickupOrderMapper.deleteByIdAndStatus(8L, PickupOrderServiceImpl.STATUS_UNPAID)).thenReturn(0);
        assertServiceException(() -> pickupOrderService.deleteOrder(8L), PICKUP_ORDER_STATUS_ERROR);

        when(pickupOrderMapper.selectById(7L)).thenReturn(
                PickupOrderDO.builder().id(7L).status(PickupOrderServiceImpl.STATUS_UNPAID).build());
        when(pickupOrderMapper.deleteByIdAndStatus(7L, PickupOrderServiceImpl.STATUS_UNPAID)).thenReturn(1);
        pickupOrderService.deleteOrder(7L);
        verify(pickupOrderMapper, times(1)).deleteByIdAndStatus(7L, PickupOrderServiceImpl.STATUS_UNPAID);
        verify(pickupOrderLogMapper, times(1)).insert(any(PickupOrderLogDO.class));
    }

    @Test
    void testCreateAppOrder_guestTokenAndValidations() {
        AppPickupOrderCreateReqVO req = new AppPickupOrderCreateReqVO();
        AppPickupOrderCreateReqVO.Item item = new AppPickupOrderCreateReqVO.Item();
        item.setProductId(1L);
        item.setSpecs(Arrays.asList("大杯", "微糖"));
        item.setQuantity(2);
        req.setItems(Collections.singletonList(item));
        req.setPayPrice(new BigDecimal("130.00"));
        req.setRemark("去冰");

        // 無效 guest-token
        assertServiceException(() -> pickupOrderService.createAppOrder("", req), PICKUP_ORDER_GUEST_TOKEN_INVALID);
        assertServiceException(() -> pickupOrderService.createAppOrder("INVALID_TOKEN", req), PICKUP_ORDER_GUEST_TOKEN_INVALID);

        // 超過未完成訂單上限
        when(pickupOrderMapper.selectActiveCountByGuestToken(VALID_GUEST_TOKEN)).thenReturn(3L);
        assertServiceException(() -> pickupOrderService.createAppOrder(VALID_GUEST_TOKEN, req), PICKUP_ORDER_ACTIVE_LIMIT_EXCEEDED);

        // 價格不一致
        when(pickupOrderMapper.selectActiveCountByGuestToken(VALID_GUEST_TOKEN)).thenReturn(0L);
        ProductDO p1 = ProductDO.builder()
                .id(1L).name("黑糖珍珠鮮奶").storeName("總店").price(new BigDecimal("70.00"))
                .specType(1).specItems("[{\"value\":\"杯型\",\"detail\":[\"中杯\",\"大杯\"]},{\"value\":\"甜度\",\"detail\":[\"微糖\",\"無糖\"]}]")
                .status(1).build();
        when(productMapper.selectByIds(any())).thenReturn(Collections.singletonList(p1));
        assertServiceException(() -> pickupOrderService.createAppOrder(VALID_GUEST_TOKEN, req), PICKUP_ORDER_PRICE_CHANGED);

        // 規格順序錯誤
        req.setPayPrice(new BigDecimal("140.00"));
        item.setSpecs(Arrays.asList("微糖", "大杯"));
        assertServiceException(() -> pickupOrderService.createAppOrder(VALID_GUEST_TOKEN, req), PICKUP_ORDER_SPEC_INVALID);

        // 正常建立訂單
        item.setSpecs(Arrays.asList("大杯", "微糖"));
        doAnswer(invocation -> {
            PickupOrderDO o = invocation.getArgument(0);
            o.setId(99L);
            return 1;
        }).when(pickupOrderMapper).insert(any(PickupOrderDO.class));

        Long orderId = pickupOrderService.createAppOrder(VALID_GUEST_TOKEN, req);
        assertEquals(99L, orderId);

        ArgumentCaptor<PickupOrderLogDO> logCaptor = ArgumentCaptor.forClass(PickupOrderLogDO.class);
        verify(pickupOrderLogMapper).insert(logCaptor.capture());
        assertEquals("訪客", logCaptor.getValue().getOperator());
    }

    @Test
    void testCancelAppOrder_validationsAndSuccess() {
        // 找不到訂單（或屬於他人）
        when(pickupOrderMapper.selectByIdAndGuestToken(100L, VALID_GUEST_TOKEN)).thenReturn(null);
        assertServiceException(() -> pickupOrderService.cancelAppOrder(VALID_GUEST_TOKEN, 100L), PICKUP_ORDER_NOT_EXISTS);

        // 已有餐點出餐，不可取消
        when(pickupOrderMapper.selectByIdAndGuestToken(101L, VALID_GUEST_TOKEN)).thenReturn(
                PickupOrderDO.builder().id(101L).status(PickupOrderServiceImpl.STATUS_PREPARING)
                        .payStatus(PickupOrderServiceImpl.PAY_STATUS_UNPAID).build());
        when(pickupOrderItemMapper.selectServedCountByOrderId(101L)).thenReturn(1L);
        assertServiceException(() -> pickupOrderService.cancelAppOrder(VALID_GUEST_TOKEN, 101L), PICKUP_ORDER_CANCEL_NOT_ALLOWED);

        // 正常取消
        when(pickupOrderMapper.selectByIdAndGuestToken(102L, VALID_GUEST_TOKEN)).thenReturn(
                PickupOrderDO.builder().id(102L).status(PickupOrderServiceImpl.STATUS_PREPARING)
                        .payStatus(PickupOrderServiceImpl.PAY_STATUS_UNPAID).build());
        when(pickupOrderItemMapper.selectServedCountByOrderId(102L)).thenReturn(0L);
        when(pickupOrderMapper.updateByIdAndStatus(eq(102L), eq(PickupOrderServiceImpl.STATUS_PREPARING), any()))
                .thenReturn(1);

        pickupOrderService.cancelAppOrder(VALID_GUEST_TOKEN, 102L);
        ArgumentCaptor<PickupOrderDO> orderCaptor = ArgumentCaptor.forClass(PickupOrderDO.class);
        verify(pickupOrderMapper).updateByIdAndStatus(eq(102L), eq(PickupOrderServiceImpl.STATUS_PREPARING), orderCaptor.capture());
        assertEquals(PickupOrderServiceImpl.STATUS_CANCELLED, orderCaptor.getValue().getStatus());
        ArgumentCaptor<PickupOrderLogDO> logCaptor = ArgumentCaptor.forClass(PickupOrderLogDO.class);
        verify(pickupOrderLogMapper).insert(logCaptor.capture());
        assertEquals("訪客", logCaptor.getValue().getOperator());
    }

    @Test
    void testCreateAppOrder_withDeskSnapshotAndStats() {
        AppPickupOrderCreateReqVO req = new AppPickupOrderCreateReqVO();
        AppPickupOrderCreateReqVO.Item item = new AppPickupOrderCreateReqVO.Item();
        item.setProductId(1L);
        item.setSpecs(Collections.singletonList("預設規格"));
        item.setQuantity(1);
        req.setItems(Collections.singletonList(item));
        req.setPayPrice(new BigDecimal("135.00"));
        req.setDeskId(4L);

        when(pickupOrderMapper.selectActiveCountByGuestToken(VALID_GUEST_TOKEN)).thenReturn(0L);
        ProductDO p1 = ProductDO.builder()
                .id(1L).name("招牌雞排便當").storeName("總店").price(new BigDecimal("135.00"))
                .specType(0).specItems("[]").status(1).build();
        when(productMapper.selectByIds(any())).thenReturn(Collections.singletonList(p1));

        // 停用桌號不可下單
        when(deskMapper.selectById(4L))
                .thenReturn(DeskDO.builder().id(4L).storeName("總店").number("a1").status(0).build());
        assertServiceException(() -> pickupOrderService.createAppOrder(VALID_GUEST_TOKEN, req), DESK_DISABLED);

        // 啟用桌號帶樓層快照並累計統計
        when(deskMapper.selectById(4L))
                .thenReturn(DeskDO.builder().id(4L).storeName("總店").floorId(10L).number("a1").status(1).build());
        when(deskFloorMapper.selectById(10L))
                .thenReturn(DeskFloorDO.builder().id(10L).storeName("總店").name("1F").status(1).build());
        doAnswer(invocation -> {
            PickupOrderDO o = invocation.getArgument(0);
            o.setId(200L);
            return 1;
        }).when(pickupOrderMapper).insert(any(PickupOrderDO.class));

        Long orderId = pickupOrderService.createAppOrder(VALID_GUEST_TOKEN, req);
        assertEquals(200L, orderId);

        ArgumentCaptor<PickupOrderDO> orderCaptor = ArgumentCaptor.forClass(PickupOrderDO.class);
        verify(pickupOrderMapper).insert(orderCaptor.capture());
        assertEquals(4L, orderCaptor.getValue().getDeskId());
        assertEquals("a1", orderCaptor.getValue().getDeskNumber());
        assertEquals("1F", orderCaptor.getValue().getFloorName());
        verify(deskMapper).incrementOrderStats(eq(4L), eq(new BigDecimal("135.00")), any());
    }

}
