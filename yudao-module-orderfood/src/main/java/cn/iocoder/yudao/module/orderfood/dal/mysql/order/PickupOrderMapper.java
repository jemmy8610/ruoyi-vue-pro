package cn.iocoder.yudao.module.orderfood.dal.mysql.order;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.order.vo.PickupOrderSummaryReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.order.vo.AppPickupOrderPageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.order.PickupOrderDO;
import cn.iocoder.yudao.module.orderfood.service.order.PickupOrderServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 自取訂單 Mapper
 */
@Mapper
public interface PickupOrderMapper extends BaseMapperX<PickupOrderDO> {

    default PageResult<PickupOrderDO> selectPage(PickupOrderPageReqVO reqVO) {
        LambdaQueryWrapperX<PickupOrderDO> wrapper = new LambdaQueryWrapperX<PickupOrderDO>()
                .likeIfPresent(PickupOrderDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(PickupOrderDO::getUserNickname, reqVO.getUserNickname())
                .likeIfPresent(PickupOrderDO::getUserMobile, reqVO.getUserMobile())
                .eqIfPresent(PickupOrderDO::getDeskId, reqVO.getDeskId())
                .eqIfPresent(PickupOrderDO::getPayType, reqVO.getPayType())
                .betweenIfPresent(PickupOrderDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(PickupOrderDO::getId);
        if (reqVO.getStatus() != null) {
            if (Integer.valueOf(PickupOrderServiceImpl.STATUS_REFUNDING).equals(reqVO.getStatus())) {
                wrapper.in(PickupOrderDO::getStatus, Arrays.asList(
                        PickupOrderServiceImpl.STATUS_REFUNDING, PickupOrderServiceImpl.STATUS_REFUNDED));
            } else {
                wrapper.eq(PickupOrderDO::getStatus, reqVO.getStatus());
            }
        }
        return selectPage(reqVO, wrapper);
    }

    default PageResult<PickupOrderDO> selectAppPage(String guestToken, AppPickupOrderPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<PickupOrderDO>()
                .eq(PickupOrderDO::getGuestToken, guestToken)
                .eqIfPresent(PickupOrderDO::getStatus, reqVO.getStatus())
                .orderByDesc(PickupOrderDO::getId));
    }

    default PickupOrderDO selectByIdAndGuestToken(Long id, String guestToken) {
        return selectOne(new LambdaQueryWrapperX<PickupOrderDO>()
                .eq(PickupOrderDO::getId, id)
                .eq(PickupOrderDO::getGuestToken, guestToken));
    }

    default Long selectActiveCountByGuestToken(String guestToken) {
        return selectCount(new LambdaQueryWrapperX<PickupOrderDO>()
                .eq(PickupOrderDO::getGuestToken, guestToken)
                .in(PickupOrderDO::getStatus, Arrays.asList(
                        PickupOrderServiceImpl.STATUS_PREPARING,
                        PickupOrderServiceImpl.STATUS_WAIT_PICKUP)));
    }

    default Long selectTodayCount(LocalDateTime startOfDay) {
        return selectCount(new LambdaQueryWrapperX<PickupOrderDO>()
                .ge(PickupOrderDO::getCreateTime, startOfDay));
    }

    default int updateByIdAndStatus(Long id, Integer status, PickupOrderDO update) {
        return update(update, new LambdaQueryWrapperX<PickupOrderDO>()
                .eq(PickupOrderDO::getId, id)
                .eq(PickupOrderDO::getStatus, status));
    }

    default int deleteByIdAndStatus(Long id, Integer status) {
        return delete(new LambdaQueryWrapperX<PickupOrderDO>()
                .eq(PickupOrderDO::getId, id)
                .eq(PickupOrderDO::getStatus, status));
    }

    default Map<String, Object> selectOrderSummary(PickupOrderSummaryReqVO reqVO) {
        QueryWrapper<PickupOrderDO> wrapper = new QueryWrapper<PickupOrderDO>()
                .select(
                        "COALESCE(SUM(CASE WHEN pay_status = 1 THEN pay_price ELSE 0 END), 0) AS total_turnover",
                        "COALESCE(SUM(CASE WHEN status = 50 THEN refund_price ELSE 0 END), 0) AS refund_amount",
                        "COALESCE(SUM(CASE WHEN status IN (10, 20, 30) THEN 1 ELSE 0 END), 0) AS valid_order_count"
                );
        if (reqVO != null) {
            if (reqVO.getPayType() != null) {
                wrapper.eq("pay_type", reqVO.getPayType());
            }
            LocalDateTime[] createTime = reqVO.getCreateTime();
            if (createTime != null && createTime.length == 2) {
                if (createTime[0] != null) {
                    wrapper.ge("create_time", createTime[0]);
                }
                if (createTime[1] != null) {
                    wrapper.le("create_time", createTime[1]);
                }
            }
        }
        List<Map<String, Object>> rows = selectMaps(wrapper);
        return CollUtil.isNotEmpty(rows) && rows.get(0) != null ? rows.get(0) : Collections.emptyMap();
    }

}
