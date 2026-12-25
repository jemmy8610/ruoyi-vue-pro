package cn.iocoder.yudao.module.orderfood.dal.mysql.order;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderLogDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 自取訂單操作紀錄 Mapper
 */
@Mapper
public interface PickupOrderLogMapper extends BaseMapperX<PickupOrderLogDO> {

    default List<PickupOrderLogDO> selectListByOrderId(Long orderId) {
        return selectList(new LambdaQueryWrapperX<PickupOrderLogDO>()
                .eq(PickupOrderLogDO::getOrderId, orderId)
                .orderByDesc(PickupOrderLogDO::getCreateTime)
                .orderByDesc(PickupOrderLogDO::getId));
    }

}
