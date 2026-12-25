package cn.iocoder.yudao.module.orderfood.dal.mysql.category;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.category.vo.CategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.category.CategoryDO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 商品分類 Mapper
 */
@Mapper
public interface CategoryMapper extends BaseMapperX<CategoryDO> {

    default PageResult<CategoryDO> selectPage(CategoryPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<CategoryDO>()
                .likeIfPresent(CategoryDO::getName, reqVO.getName())
                .likeIfPresent(CategoryDO::getStoreName, reqVO.getStoreName())
                .eqIfPresent(CategoryDO::getStatus, reqVO.getStatus())
                .orderByAsc(CategoryDO::getSort)
                .orderByAsc(CategoryDO::getId));
    }

    default List<CategoryDO> selectStoreNameList() {
        return selectList(new QueryWrapper<CategoryDO>()
                .select("DISTINCT store_name"));
    }

    default List<CategoryDO> selectListByStatus(Integer status) {
        return selectList(new LambdaQueryWrapperX<CategoryDO>()
                .eqIfPresent(CategoryDO::getStatus, status)
                .orderByAsc(CategoryDO::getSort)
                .orderByAsc(CategoryDO::getId));
    }

}
