package cn.iocoder.yudao.module.orderfood.dal.mysql.desk;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 桌號分類 Mapper
 */
@Mapper
public interface DeskCategoryMapper extends BaseMapperX<DeskCategoryDO> {

    default PageResult<DeskCategoryDO> selectPage(DeskCategoryPageReqVO reqVO) {
        return selectPage(reqVO, buildQuery(reqVO));
    }

    default List<DeskCategoryDO> selectList(DeskCategoryPageReqVO reqVO) {
        return selectList(buildQuery(reqVO));
    }

    default LambdaQueryWrapperX<DeskCategoryDO> buildQuery(DeskCategoryPageReqVO reqVO) {
        LambdaQueryWrapperX<DeskCategoryDO> wrapper = new LambdaQueryWrapperX<DeskCategoryDO>()
                .eqIfPresent(DeskCategoryDO::getStoreName, reqVO.getStoreName())
                .likeIfPresent(DeskCategoryDO::getName, reqVO.getName())
                .eqIfPresent(DeskCategoryDO::getStatus, reqVO.getStatus());
        wrapper.orderByAsc(DeskCategoryDO::getSort)
                .orderByDesc(DeskCategoryDO::getId);
        return wrapper;
    }

    default List<DeskCategoryDO> selectSimpleList(String storeName) {
        return selectList(new LambdaQueryWrapperX<DeskCategoryDO>()
                .eq(DeskCategoryDO::getStatus, 0)
                .eqIfPresent(DeskCategoryDO::getStoreName, storeName)
                .orderByAsc(DeskCategoryDO::getSort)
                .orderByAsc(DeskCategoryDO::getId));
    }

    default DeskCategoryDO selectByStoreAndName(String storeName, String name) {
        return selectOne(new LambdaQueryWrapperX<DeskCategoryDO>()
                .eq(DeskCategoryDO::getStoreName, storeName)
                .eq(DeskCategoryDO::getName, name)
                .last("LIMIT 1"));
    }

    default List<DeskCategoryDO> selectStoreNameList() {
        return selectList(new QueryWrapper<DeskCategoryDO>()
                .select("DISTINCT store_name"));
    }

}
