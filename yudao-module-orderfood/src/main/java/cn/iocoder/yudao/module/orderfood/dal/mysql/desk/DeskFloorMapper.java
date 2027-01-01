package cn.iocoder.yudao.module.orderfood.dal.mysql.desk;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 門店樓層 Mapper
 */
@Mapper
public interface DeskFloorMapper extends BaseMapperX<DeskFloorDO> {

    default List<DeskFloorDO> selectListByStore(String storeName, Integer status) {
        return selectList(new LambdaQueryWrapperX<DeskFloorDO>()
                .eqIfPresent(DeskFloorDO::getStoreName, storeName)
                .eqIfPresent(DeskFloorDO::getStatus, status)
                .orderByAsc(DeskFloorDO::getSortOrder)
                .orderByAsc(DeskFloorDO::getId));
    }

    default DeskFloorDO selectByStoreAndName(String storeName, String name) {
        return selectOne(new LambdaQueryWrapperX<DeskFloorDO>()
                .eq(DeskFloorDO::getStoreName, storeName)
                .eq(DeskFloorDO::getName, name));
    }

    default Long selectActiveCountByStore(String storeName) {
        return selectCount(new LambdaQueryWrapperX<DeskFloorDO>()
                .eqIfPresent(DeskFloorDO::getStoreName, storeName)
                .eq(DeskFloorDO::getStatus, 1));
    }

    default List<DeskFloorDO> selectStoreNameList() {
        return selectList(new QueryWrapper<DeskFloorDO>()
                .select("DISTINCT store_name"));
    }

}
