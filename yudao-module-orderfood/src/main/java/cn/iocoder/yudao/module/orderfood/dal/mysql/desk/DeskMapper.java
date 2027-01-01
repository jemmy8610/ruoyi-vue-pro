package cn.iocoder.yudao.module.orderfood.dal.mysql.desk;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskPageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskDO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 門店桌號 Mapper
 */
@Mapper
public interface DeskMapper extends BaseMapperX<DeskDO> {

    default PageResult<DeskDO> selectPage(DeskPageReqVO reqVO) {
        return selectPage(reqVO, buildQuery(reqVO));
    }

    default List<DeskDO> selectList(DeskPageReqVO reqVO) {
        return selectList(buildQuery(reqVO));
    }

    default LambdaQueryWrapperX<DeskDO> buildQuery(DeskPageReqVO reqVO) {
        LambdaQueryWrapperX<DeskDO> wrapper = new LambdaQueryWrapperX<DeskDO>()
                .eqIfPresent(DeskDO::getStoreName, reqVO.getStoreName())
                .eqIfPresent(DeskDO::getCategoryId, reqVO.getCategoryId())
                .likeIfPresent(DeskDO::getNumber, reqVO.getNumber())
                .eqIfPresent(DeskDO::getStatus, reqVO.getStatus())
                .orderByDesc(DeskDO::getId);
        if (Boolean.TRUE.equals(reqVO.getUnassignedFloorOnly())) {
            wrapper.isNull(DeskDO::getFloorId);
        } else {
            wrapper.eqIfPresent(DeskDO::getFloorId, reqVO.getFloorId());
        }
        return wrapper;
    }

    default DeskDO selectByStoreAndNumber(String storeName, String number) {
        return selectOne(new LambdaQueryWrapperX<DeskDO>()
                .eq(DeskDO::getStoreName, storeName)
                .eq(DeskDO::getNumber, number));
    }

    default List<DeskDO> selectByStoreAndNumbers(String storeName, Collection<String> numbers) {
        if (CollUtil.isEmpty(numbers)) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapperX<DeskDO>()
                .eq(DeskDO::getStoreName, storeName)
                .in(DeskDO::getNumber, numbers));
    }

    default Long selectCountByCategoryId(Long categoryId) {
        return selectCount(new LambdaQueryWrapperX<DeskDO>()
                .eq(DeskDO::getCategoryId, categoryId));
    }

    default Long selectCountByFloorId(Long floorId) {
        return selectCount(new LambdaQueryWrapperX<DeskDO>()
                .eq(DeskDO::getFloorId, floorId));
    }

    default Long selectUnassignedFloorCount(String storeName) {
        return selectCount(new LambdaQueryWrapperX<DeskDO>()
                .eqIfPresent(DeskDO::getStoreName, storeName)
                .isNull(DeskDO::getFloorId));
    }

    default Map<Long, Long> selectFloorDeskCountMap(String storeName) {
        QueryWrapper<DeskDO> wrapper = new QueryWrapper<DeskDO>()
                .select("floor_id AS floor_id", "COUNT(1) AS cnt")
                .isNotNull("floor_id")
                .groupBy("floor_id");
        if (StrUtil.isNotBlank(storeName)) {
            wrapper.eq("store_name", storeName);
        }
        List<Map<String, Object>> rows = selectMaps(wrapper);
        Map<Long, Long> result = new HashMap<>();
        for (Map<String, Object> row : rows) {
            if (row == null || row.get("floor_id") == null) {
                continue;
            }
            Long floorId = ((Number) row.get("floor_id")).longValue();
            Long count = row.get("cnt") instanceof Number n ? n.longValue() : 0L;
            result.put(floorId, count);
        }
        return result;
    }

    default int updateFloorByIds(String storeName, Collection<Long> ids, Long floorId) {
        return update(null, new LambdaUpdateWrapper<DeskDO>()
                .eq(DeskDO::getStoreName, storeName)
                .in(DeskDO::getId, ids)
                .set(DeskDO::getFloorId, floorId));
    }

    default int updateFloorForUnassignedByStore(String storeName, Long floorId) {
        return update(null, new LambdaUpdateWrapper<DeskDO>()
                .eq(DeskDO::getStoreName, storeName)
                .isNull(DeskDO::getFloorId)
                .set(DeskDO::getFloorId, floorId));
    }

    default int incrementOrderStats(Long id, java.math.BigDecimal amount, java.time.LocalDateTime orderTime) {
        java.math.BigDecimal safeAmount = amount != null ? amount : java.math.BigDecimal.ZERO;
        return update(null, new LambdaUpdateWrapper<DeskDO>()
                .eq(DeskDO::getId, id)
                .setSql("order_count = order_count + 1, consume_amount = consume_amount + {0}", safeAmount)
                .set(DeskDO::getLastOrderTime, orderTime));
    }

    default List<DeskDO> selectStoreNameList() {
        return selectList(new QueryWrapper<DeskDO>()
                .select("DISTINCT store_name"));
    }

}
