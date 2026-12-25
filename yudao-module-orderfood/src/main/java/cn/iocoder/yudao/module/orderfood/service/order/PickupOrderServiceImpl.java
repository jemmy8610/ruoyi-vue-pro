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

    private static final int PAY_STATUS_PAID = 1;

    private static final int STATUS_PREPARING = 10;
    private static final int STATUS_WAIT_PICKUP = 20;
    private static final int STATUS_COMPLETED = 30;
    private static final int STATUS_REFUNDING = 40;
    private static final int STATUS_REFUNDED = 50;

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
        List<PickupOrderDO> orders = pickupOrderMapper.selectListForSummary(reqVO);
        BigDecimal totalTurnover = BigDecimal.ZERO;
        BigDecimal refundAmount = BigDecimal.ZERO;
        long validOrderCount = 0L;
        for (PickupOrderDO order : orders) {
            if (Objects.equals(order.getPayStatus(), PAY_STATUS_PAID) && order.getPayPrice() != null) {
                totalTurnover = totalTurnover.add(order.getPayPrice());
            }
            if (Objects.equals(order.getStatus(), STATUS_REFUNDED) && order.getRefundPrice() != null) {
                refundAmount = refundAmount.add(order.getRefundPrice());
            }
            if (Objects.equals(order.getStatus(), STATUS_PREPARING)
                    || Objects.equals(order.getStatus(), STATUS_WAIT_PICKUP)
                    || Objects.equals(order.getStatus(), STATUS_COMPLETED)) {
                validOrderCount++;
            }
        }
        BigDecimal estimatedIncome = totalTurnover.subtract(refundAmount);
        return PickupOrderSummaryRespVO.builder()
                .totalTurnover(totalTurnover)
                .estimatedIncome(estimatedIncome)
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
        validateOrderExists(item.getOrderId());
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
        pickupOrderItemMapper.updateServeStatusByOrderId(id, SERVE_STATUS_SERVED);
        pickupOrderMapper.updateById(PickupOrderDO.builder()
                .id(id)
                .status(STATUS_WAIT_PICKUP)
                .build());
        addLog(id, "訂單已完成出單，等待顧客取餐");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePickup(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        if (!Objects.equals(order.getStatus(), STATUS_WAIT_PICKUP)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        pickupOrderMapper.updateById(PickupOrderDO.builder()
                .id(id)
                .status(STATUS_COMPLETED)
                .build());
        addLog(id, "顧客已核銷取餐，訂單完成");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmRefund(Long id) {
        PickupOrderDO order = validateOrderExists(id);
        if (!Objects.equals(order.getStatus(), STATUS_REFUNDING)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        BigDecimal refundPrice = order.getPayPrice() != null ? order.getPayPrice() : BigDecimal.ZERO;
        pickupOrderMapper.updateById(PickupOrderDO.builder()
                .id(id)
                .status(STATUS_REFUNDED)
                .refundPrice(refundPrice)
                .build());
        addLog(id, "管理員確認退款，退款金額 $" + refundPrice);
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
    public void deleteOrder(Long id) {
        validateOrderExists(id);
        pickupOrderMapper.deleteById(id);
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
