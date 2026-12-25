package cn.iocoder.yudao.module.orderfood.dal.mysql.order;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderSummaryReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Arrays;
import java.util.List;

/**
 * 自取訂單 Mapper
 */
@Mapper
public interface PickupOrderMapper extends BaseMapperX<PickupOrderDO> {

    default PageResult<PickupOrderDO> selectPage(PickupOrderPageReqVO reqVO) {
        LambdaQueryWrapperX<PickupOrderDO> wrapper = new LambdaQueryWrapperX<PickupOrderDO>()
                .likeIfPresent(PickupOrderDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(PickupOrderDO::getUserMobile, reqVO.getUserMobile())
                .eqIfPresent(PickupOrderDO::getPayType, reqVO.getPayType())
                .betweenIfPresent(PickupOrderDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(PickupOrderDO::getId);
        if (reqVO.getStatus() != null) {
            if (Integer.valueOf(40).equals(reqVO.getStatus())) {
                wrapper.in(PickupOrderDO::getStatus, Arrays.asList(40, 50));
            } else {
                wrapper.eq(PickupOrderDO::getStatus, reqVO.getStatus());
            }
        }
        return selectPage(reqVO, wrapper);
    }

    default List<PickupOrderDO> selectListForSummary(PickupOrderSummaryReqVO reqVO) {
        return selectList(new LambdaQueryWrapperX<PickupOrderDO>()
                .eqIfPresent(PickupOrderDO::getPayType, reqVO.getPayType())
                .betweenIfPresent(PickupOrderDO::getCreateTime, reqVO.getCreateTime()));
    }

}
