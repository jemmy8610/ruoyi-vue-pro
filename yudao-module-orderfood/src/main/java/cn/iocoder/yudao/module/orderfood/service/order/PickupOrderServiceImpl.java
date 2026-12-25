package cn.iocoder.yudao.module.orderfood.service.order;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.*;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderItemDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderLogDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderItemMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderLogMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.order.PickupOrderMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMultiMap;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.*;

/**
 * 自取訂單 Service 實作類
 */
@Service
@Validated
public class PickupOrderServiceImpl implements PickupOrderService {

    public static final int STATUS_UNPAID = 0;
    public static final int STATUS_PREPARING = 10;
    public static final int STATUS_WAIT_PICKUP = 20;
    public static final int STATUS_COMPLETED = 30;
    public static final int STATUS_REFUNDING = 40;
    public static final int STATUS_REFUNDED = 50;

    private static final int SERVE_STATUS_SERVED = 1;

    @Resource
    private PickupOrderMapper pickupOrderMapper;

    @Resource
    private PickupOrderItemMapper pickupOrderItemMapper;

    @Resource
    private PickupOrderLogMapper pickupOrderLogMapper;

    @Override
    public PageResult<PickupOrderRespVO> getOrderPage(PickupOrderPageReqVO reqVO) {
        PageResult<PickupOrderDO> pageResult = pickupOrderMapper.selectPage(reqVO);
        if (CollUtil.isEmpty(pageResult.getList())) {
            return PageResult.empty(pageResult.getTotal());
        }
        // 批次載入訂單餐點明細，避免 N+1 查詢
        List<Long> orderIds = convertList(pageResult.getList(), PickupOrderDO::getId);
        List<PickupOrderItemDO> items = pickupOrderItemMapper.selectListByOrderIds(orderIds);
        Map<Long, List<PickupOrderItemVO>> itemMap = convertMultiMap(items, PickupOrderItemDO::getOrderId,
                item -> BeanUtils.toBean(item, PickupOrderItemVO.class));
        return BeanUtils.toBean(pageResult, PickupOrderRespVO.class,
                respVO -> respVO.setItems(itemMap.getOrDefault(respVO.getId(), Collections.emptyList())));
    }

    @Override
    public PickupOrderSummaryRespVO getOrderSummary(PickupOrderSummaryReqVO reqVO) {
        Map<String, Object> row = pickupOrderMapper.selectOrderSummary(reqVO);
        BigDecimal totalTurnover = toBigDecimal(getIgnoreCase(row, "total_turnover"));
        BigDecimal refundAmount = toBigDecimal(getIgnoreCase(row, "refund_amount"));
        long validOrderCount = toLong(getIgnoreCase(row, "valid_order_count"));
        return PickupOrderSummaryRespVO.builder()
                .totalTurnover(totalTurnover)
                .estimatedIncome(totalTurnover.subtract(refundAmount))
                .validOrderCount(validOrderCount)
                .refundAmount(refundAmount)
                .build();
    }

    @Override
    public PickupOrderRespVO getOrderDetail(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        PickupOrderRespVO respVO = BeanUtils.toBean(order, PickupOrderRespVO.class);
        respVO.setItems(BeanUtils.toBean(pickupOrderItemMapper.selectListByOrderId(id), PickupOrderItemVO.class));
        respVO.setLogs(BeanUtils.toBean(pickupOrderLogMapper.selectListByOrderId(id), PickupOrderLogVO.class));
        return respVO;
    }

    @Override
    public List<PickupOrderLogVO> getOrderLogs(Long orderId) {
        return BeanUtils.toBean(pickupOrderLogMapper.selectListByOrderId(orderId), PickupOrderLogVO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void serveOrderItem(Long itemId) {
        PickupOrderItemDO item = pickupOrderItemMapper.selectById(itemId);
        if (item == null) {
            throw exception(PICKUP_ORDER_ITEM_NOT_EXISTS);
        }
        PickupOrderDO order = validateOrderExists(item.getOrderId());
        if (!Objects.equals(order.getStatus(), STATUS_PREPARING)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        if (Objects.equals(item.getServeStatus(), SERVE_STATUS_SERVED)) {
            return;
        }
        pickupOrderItemMapper.updateById(PickupOrderItemDO.builder()
                .id(itemId)
                .serveStatus(SERVE_STATUS_SERVED)
                .build());
        addLog(item.getOrderId(), "餐點「" + item.getProductName() + "」已出餐");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePrepare(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        if (!Objects.equals(order.getStatus(), STATUS_PREPARING)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        int updated = pickupOrderMapper.updateByIdAndStatus(id, STATUS_PREPARING,
                PickupOrderDO.builder().status(STATUS_WAIT_PICKUP).build());
        if (updated == 0) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        pickupOrderItemMapper.updateServeStatusByOrderId(id, SERVE_STATUS_SERVED);
        addLog(id, "訂單已完成出單，等待顧客取餐");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePickup(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        if (!Objects.equals(order.getStatus(), STATUS_WAIT_PICKUP)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        int updated = pickupOrderMapper.updateByIdAndStatus(id, STATUS_WAIT_PICKUP,
                PickupOrderDO.builder().status(STATUS_COMPLETED).build());
        if (updated == 0) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        addLog(id, "顧客已核銷取餐，訂單完成");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmRefund(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        if (!Objects.equals(order.getStatus(), STATUS_REFUNDING)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        // shortcut: 尚未串接第三方金流退款，開放線上收款前須改由支付退款回呼更新狀態
        BigDecimal refundPrice = order.getPayPrice() != null ? order.getPayPrice() : BigDecimal.ZERO;
        int updated = pickupOrderMapper.updateByIdAndStatus(id, STATUS_REFUNDING,
                PickupOrderDO.builder().status(STATUS_REFUNDED).refundPrice(refundPrice).build());
        if (updated == 0) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        addLog(id, "管理員標記為已線下退款，退款金額 $" + refundPrice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOrderRemark(PickupOrderRemarkReqVO reqVO) {
        validateOrderExists(reqVO.getId());
        String remark = reqVO.getRemark() != null ? reqVO.getRemark() : "";
        pickupOrderMapper.updateById(PickupOrderDO.builder()
                .id(reqVO.getId())
                .remark(remark)
                .build());
        addLog(reqVO.getId(), "修改訂單備註：" + remark);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrder(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        if (!Objects.equals(order.getStatus(), STATUS_UNPAID)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        pickupOrderMapper.deleteById(id);
        addLog(id, "刪除未支付自取訂單");
    }

    private static Object getIgnoreCase(Map<String, Object> map, String key) {
        if (map == null || map.isEmpty()) {
            return null;
        }
        if (map.containsKey(key)) {
            return map.get(key);
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static BigDecimal toBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val instanceof BigDecimal) {
            return (BigDecimal) val;
        }
        return new BigDecimal(val.toString());
    }

    private static long toLong(Object val) {
        if (val == null) {
            return 0L;
        }
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        return Long.parseLong(val.toString());
    }

    private PickupOrderDO validateOrderExists(Long id) {
        PickupOrderDO order = pickupOrderMapper.selectById(id);
        if (order == null) {
            throw exception(PICKUP_ORDER_NOT_EXISTS);
        }
        return order;
    }

    private void addLog(Long orderId, String content) {
        String nickname = SecurityFrameworkUtils.getLoginUserNickname();
        String operator = StrUtil.isNotBlank(nickname) ? nickname : "管理員";
        pickupOrderLogMapper.insert(PickupOrderLogDO.builder()
                .orderId(orderId)
                .content(content)
                .operator(operator)
                .build());
    }

}
