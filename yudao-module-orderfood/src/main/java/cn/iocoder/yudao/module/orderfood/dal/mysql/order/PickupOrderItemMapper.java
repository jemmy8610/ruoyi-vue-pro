package cn.iocoder.yudao.module.orderfood.dal.mysql.order;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderItemDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 自取訂單餐點明細 Mapper
 */
@Mapper
public interface PickupOrderItemMapper extends BaseMapperX<PickupOrderItemDO> {

    default List<PickupOrderItemDO> selectListByOrderId(Long orderId) {
        return selectList(new LambdaQueryWrapperX<PickupOrderItemDO>()
                .eq(PickupOrderItemDO::getOrderId, orderId)
                .orderByAsc(PickupOrderItemDO::getId));
    }

    default List<PickupOrderItemDO> selectListByOrderIds(Collection<Long> orderIds) {
        if (CollUtil.isEmpty(orderIds)) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapperX<PickupOrderItemDO>()
                .in(PickupOrderItemDO::getOrderId, orderIds)
                .orderByAsc(PickupOrderItemDO::getId));
    }

    default int updateServeStatusByOrderId(Long orderId, Integer serveStatus) {
        return update(PickupOrderItemDO.builder().serveStatus(serveStatus).build(),
                new LambdaQueryWrapperX<PickupOrderItemDO>()
                        .eq(PickupOrderItemDO::getOrderId, orderId));
    }

    default Long selectServedCountByOrderId(Long orderId) {
        return selectCount(new LambdaQueryWrapperX<PickupOrderItemDO>()
                .eq(PickupOrderItemDO::getOrderId, orderId)
                .eq(PickupOrderItemDO::getServeStatus, 1));
    }

}
