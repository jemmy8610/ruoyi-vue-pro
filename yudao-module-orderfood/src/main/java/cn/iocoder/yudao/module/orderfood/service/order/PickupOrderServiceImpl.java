package cn.iocoder.yudao.module.orderfood.service.order;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.*;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecItemVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderCreateReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderItemRespVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderRespVO;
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
import cn.iocoder.yudao.module.orderfood.service.product.ProductServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.*;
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
    public static final int STATUS_CANCELLED = 60;

    public static final int PAY_TYPE_CASH = 4;
    public static final int PAY_STATUS_UNPAID = 0;
    public static final int PAY_STATUS_PAID = 1;

    private static final int SERVE_STATUS_PENDING = 0;
    private static final int SERVE_STATUS_SERVED = 1;

    private static final String DEFAULT_STORE_NAME = "總店";
    private static final String DEFAULT_SPEC_NAME = "預設規格";
    private static final String GUEST_OPERATOR = "訪客";
    private static final int MAX_ACTIVE_ORDERS_PER_GUEST = 3;
    private static final int MAX_ORDER_NO_RETRY = 5;
    private static final Pattern GUEST_TOKEN_PATTERN = Pattern.compile("^[0-9a-f]{32}$");
    private static final DateTimeFormatter ORDER_NO_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    @Resource
    private PickupOrderMapper pickupOrderMapper;

    @Resource
    private PickupOrderItemMapper pickupOrderItemMapper;

    @Resource
    private PickupOrderLogMapper pickupOrderLogMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private DeskMapper deskMapper;

    @Resource
    private DeskFloorMapper deskFloorMapper;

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
        PickupOrderDO.PickupOrderDOBuilder updateBuilder = PickupOrderDO.builder()
                .status(STATUS_COMPLETED);
        boolean cashCollected = Objects.equals(order.getPayType(), PAY_TYPE_CASH)
                && Objects.equals(order.getPayStatus(), PAY_STATUS_UNPAID);
        if (cashCollected) {
            updateBuilder.payStatus(PAY_STATUS_PAID).payTime(LocalDateTime.now());
        }
        int updated = pickupOrderMapper.updateByIdAndStatus(id, STATUS_WAIT_PICKUP, updateBuilder.build());
        if (updated == 0) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        addLog(id, cashCollected ? "顧客已核銷取餐並完成到店付款，訂單完成" : "顧客已核銷取餐，訂單完成");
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
        int deleted = pickupOrderMapper.deleteByIdAndStatus(id, STATUS_UNPAID);
        if (deleted == 0) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        addLog(id, "刪除未支付自取訂單");
    }

    // ========== 顧客端 APP 介面 ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAppOrder(String guestToken, AppPickupOrderCreateReqVO reqVO) {
        validateGuestToken(guestToken);
        Long activeCount = pickupOrderMapper.selectActiveCountByGuestToken(guestToken);
        if (activeCount != null && activeCount >= MAX_ACTIVE_ORDERS_PER_GUEST) {
            throw exception(PICKUP_ORDER_ACTIVE_LIMIT_EXCEEDED);
        }

        // 批次重新查詢商品，避免信任前端傳入的商品資訊與金額
        Set<Long> productIds = convertSet(reqVO.getItems(), AppPickupOrderCreateReqVO.Item::getProductId);
        Map<Long, ProductDO> productMap = convertMap(productMapper.selectByIds(productIds), ProductDO::getId);

        String storeName = null;
        BigDecimal totalPrice = BigDecimal.ZERO;
        List<PickupOrderItemDO> orderItems = new ArrayList<>(reqVO.getItems().size());
        for (AppPickupOrderCreateReqVO.Item item : reqVO.getItems()) {
            ProductDO product = productMap.get(item.getProductId());
            if (product == null || !Objects.equals(product.getStatus(), ProductServiceImpl.STATUS_ON_SHELF)) {
                throw exception(PRODUCT_NOT_EXISTS);
            }
            String itemStore = StrUtil.blankToDefault(product.getStoreName(), DEFAULT_STORE_NAME);
            if (storeName == null) {
                storeName = itemStore;
            } else if (!storeName.equals(itemStore)) {
                throw exception(PICKUP_ORDER_STORE_MISMATCH);
            }
            validateItemSpecs(product, item.getSpecs());

            BigDecimal unitPrice = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
            totalPrice = totalPrice.add(unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
            orderItems.add(PickupOrderItemDO.builder()
                    .productId(product.getId())
                    .productName(product.getName())
                    .skuName(String.join(",", item.getSpecs()))
                    .picUrl(StrUtil.nullToEmpty(product.getPicUrl()))
                    .price(unitPrice)
                    .quantity(item.getQuantity())
                    .serveStatus(SERVE_STATUS_PENDING)
                    .build());
        }

        BigDecimal payPrice = totalPrice;
        if (reqVO.getPayPrice() == null || payPrice.compareTo(reqVO.getPayPrice()) != 0) {
            throw exception(PICKUP_ORDER_PRICE_CHANGED);
        }

        // 若為掃碼堂食下單，校驗桌號有效性與同門店一致，並保留桌號與樓層名稱快照
        DeskDO boundDesk = null;
        String deskNumber = "";
        String floorName = "";
        if (reqVO.getDeskId() != null) {
            boundDesk = deskMapper.selectById(reqVO.getDeskId());
            if (boundDesk == null) {
                throw exception(DESK_NOT_EXISTS);
            }
            if (!Objects.equals(boundDesk.getStatus(), 1)) {
                throw exception(DESK_DISABLED);
            }
            String deskStore = StrUtil.blankToDefault(boundDesk.getStoreName(), DEFAULT_STORE_NAME);
            if (!deskStore.equals(storeName)) {
                throw exception(PICKUP_ORDER_STORE_MISMATCH);
            }
            deskNumber = StrUtil.nullToEmpty(boundDesk.getNumber());
            if (boundDesk.getFloorId() != null) {
                DeskFloorDO floor = deskFloorMapper.selectById(boundDesk.getFloorId());
                if (floor != null) {
                    floorName = StrUtil.nullToEmpty(floor.getName());
                }
            }
        }

        String remark = reqVO.getRemark() != null ? reqVO.getRemark().trim() : "";
        Long todayCountObj = pickupOrderMapper.selectTodayCount(LocalDate.now().atStartOfDay());
        long todayBase = todayCountObj != null ? todayCountObj : 0L;

        PickupOrderDO order = null;
        for (int attempt = 0; attempt < MAX_ORDER_NO_RETRY; attempt++) {
            String orderNo = generateOrderNo();
            String pickupCode = String.format("A%03d", todayBase + 1 + attempt);
            PickupOrderDO candidate = PickupOrderDO.builder()
                    .orderNo(orderNo)
                    .pickupCode(pickupCode)
                    .storeName(storeName)
                    .userId(0L)
                    .userNickname(GUEST_OPERATOR)
                    .userMobile("")
                    .guestToken(guestToken)
                    .totalPrice(totalPrice)
                    .couponPrice(BigDecimal.ZERO)
                    .pointPrice(BigDecimal.ZERO)
                    .vipPrice(BigDecimal.ZERO)
                    .payPrice(payPrice)
                    .refundPrice(BigDecimal.ZERO)
                    .payType(PAY_TYPE_CASH)
                    .payStatus(PAY_STATUS_UNPAID)
                    .paySerialNo("")
                    .status(STATUS_PREPARING)
                    .remark(remark)
                    .deskId(boundDesk != null ? boundDesk.getId() : null)
                    .deskNumber(deskNumber)
                    .floorName(floorName)
                    .build();
            try {
                pickupOrderMapper.insert(candidate);
                order = candidate;
                break;
            } catch (DuplicateKeyException ex) {
                if (attempt == MAX_ORDER_NO_RETRY - 1) {
                    throw exception(PICKUP_ORDER_NO_GENERATE_FAILED);
                }
            }
        }

        for (PickupOrderItemDO item : orderItems) {
            item.setOrderId(order.getId());
            pickupOrderItemMapper.insert(item);
        }
        if (boundDesk != null) {
            deskMapper.incrementOrderStats(boundDesk.getId(), payPrice, LocalDateTime.now());
            String deskDisplay = StrUtil.isNotBlank(floorName) ? floorName + " " + deskNumber : deskNumber;
            addLog(order.getId(), "顧客掃碼點餐（桌號 " + deskDisplay + "），取餐號 " + order.getPickupCode(), GUEST_OPERATOR);
        } else {
            addLog(order.getId(), "顧客提交自取訂單，取餐號 " + order.getPickupCode(), GUEST_OPERATOR);
        }
        return order.getId();
    }

    @Override
    public PageResult<AppPickupOrderRespVO> getAppOrderPage(String guestToken, AppPickupOrderPageReqVO reqVO) {
        validateGuestToken(guestToken);
        PageResult<PickupOrderDO> pageResult = pickupOrderMapper.selectAppPage(guestToken, reqVO);
        if (CollUtil.isEmpty(pageResult.getList())) {
            return PageResult.empty(pageResult.getTotal());
        }
        List<Long> orderIds = convertList(pageResult.getList(), PickupOrderDO::getId);
        List<PickupOrderItemDO> items = pickupOrderItemMapper.selectListByOrderIds(orderIds);
        Map<Long, List<AppPickupOrderItemRespVO>> itemMap = convertMultiMap(items, PickupOrderItemDO::getOrderId,
                item -> BeanUtils.toBean(item, AppPickupOrderItemRespVO.class));
        return BeanUtils.toBean(pageResult, AppPickupOrderRespVO.class,
                respVO -> respVO.setItems(itemMap.getOrDefault(respVO.getId(), Collections.emptyList())));
    }

    @Override
    public AppPickupOrderRespVO getAppOrder(String guestToken, Long id) {
        validateGuestToken(guestToken);
        PickupOrderDO order = id == null ? null : pickupOrderMapper.selectByIdAndGuestToken(id, guestToken);
        if (order == null) {
            throw exception(PICKUP_ORDER_NOT_EXISTS);
        }
        AppPickupOrderRespVO respVO = BeanUtils.toBean(order, AppPickupOrderRespVO.class);
        respVO.setItems(BeanUtils.toBean(
                pickupOrderItemMapper.selectListByOrderId(order.getId()), AppPickupOrderItemRespVO.class));
        return respVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelAppOrder(String guestToken, Long id) {
        validateGuestToken(guestToken);
        PickupOrderDO order = id == null ? null : pickupOrderMapper.selectByIdAndGuestToken(id, guestToken);
        if (order == null) {
            throw exception(PICKUP_ORDER_NOT_EXISTS);
        }
        if (!Objects.equals(order.getStatus(), STATUS_PREPARING)) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        if (!Objects.equals(order.getPayStatus(), PAY_STATUS_UNPAID)) {
            throw exception(PICKUP_ORDER_CANCEL_NOT_ALLOWED);
        }
        Long servedCount = pickupOrderItemMapper.selectServedCountByOrderId(order.getId());
        if (servedCount != null && servedCount > 0) {
            throw exception(PICKUP_ORDER_CANCEL_NOT_ALLOWED);
        }
        int updated = pickupOrderMapper.updateByIdAndStatus(order.getId(), STATUS_PREPARING,
                PickupOrderDO.builder().status(STATUS_CANCELLED).build());
        if (updated == 0) {
            throw exception(PICKUP_ORDER_STATUS_ERROR);
        }
        addLog(order.getId(), "顧客取消自取訂單", GUEST_OPERATOR);
    }

    private void validateGuestToken(String guestToken) {
        if (guestToken == null || !GUEST_TOKEN_PATTERN.matcher(guestToken).matches()) {
            throw exception(PICKUP_ORDER_GUEST_TOKEN_INVALID);
        }
    }

    private void validateItemSpecs(ProductDO product, List<String> specs) {
        if (CollUtil.isEmpty(specs)) {
            throw exception(PICKUP_ORDER_SPEC_INVALID);
        }
        List<SpecItemVO> specItems = Objects.equals(product.getSpecType(), 1) && StrUtil.isNotBlank(product.getSpecItems())
                ? JsonUtils.parseArray(product.getSpecItems(), SpecItemVO.class)
                : Collections.emptyList();
        if (CollUtil.isEmpty(specItems)) {
            if (specs.size() != 1 || !DEFAULT_SPEC_NAME.equals(specs.get(0))) {
                throw exception(PICKUP_ORDER_SPEC_INVALID);
            }
            return;
        }
        if (specs.size() != specItems.size()) {
            throw exception(PICKUP_ORDER_SPEC_INVALID);
        }
        for (int i = 0; i < specItems.size(); i++) {
            List<String> details = specItems.get(i).getDetail();
            if (CollUtil.isEmpty(details) || !details.contains(specs.get(i))) {
                throw exception(PICKUP_ORDER_SPEC_INVALID);
            }
        }
    }

    private String generateOrderNo() {
        return "OF" + ORDER_NO_FORMATTER.format(LocalDateTime.now()) + RandomUtil.randomNumbers(4);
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
        addLog(orderId, content, operator);
    }

    private void addLog(Long orderId, String content, String operator) {
        pickupOrderLogMapper.insert(PickupOrderLogDO.builder()
                .orderId(orderId)
                .content(content)
                .operator(operator)
                .build());
    }

}
