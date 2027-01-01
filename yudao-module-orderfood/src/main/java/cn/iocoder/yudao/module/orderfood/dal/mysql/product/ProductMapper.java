package cn.iocoder.yudao.module.orderfood.dal.mysql.product;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.app.product.vo.AppProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.product.ProductDO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 商品 Mapper
 */
@Mapper
public interface ProductMapper extends BaseMapperX<ProductDO> {

    default PageResult<ProductDO> selectPage(ProductPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ProductDO>()
                .likeIfPresent(ProductDO::getName, reqVO.getName())
                .likeIfPresent(ProductDO::getStoreName, reqVO.getStoreName())
                .eqIfPresent(ProductDO::getCategoryId, reqVO.getCategoryId())
                .eqIfPresent(ProductDO::getStatus, reqVO.getStatus())
                .orderByAsc(ProductDO::getSort)
                .orderByDesc(ProductDO::getId));
    }

    default PageResult<ProductDO> selectAppPage(AppProductPageReqVO reqVO) {
        LambdaQueryWrapperX<ProductDO> wrapper = new LambdaQueryWrapperX<ProductDO>()
                .eq(ProductDO::getStatus, 1)
                .likeIfPresent(ProductDO::getName, reqVO.getName())
                .eqIfPresent(ProductDO::getCategoryId, reqVO.getCategoryId());
        if ("price_asc".equals(reqVO.getSort())) {
            wrapper.orderByAsc(ProductDO::getPrice).orderByAsc(ProductDO::getId);
        } else if ("price_desc".equals(reqVO.getSort())) {
            wrapper.orderByDesc(ProductDO::getPrice).orderByAsc(ProductDO::getId);
        } else {
            wrapper.orderByAsc(ProductDO::getSort).orderByDesc(ProductDO::getId);
        }
        return selectPage(reqVO, wrapper);
    }

    default List<ProductDO> selectListByCategoryIdsAndStatus(Collection<Long> categoryIds, Integer status) {
        if (CollUtil.isEmpty(categoryIds)) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapperX<ProductDO>()
                .in(ProductDO::getCategoryId, categoryIds)
                .eq(ProductDO::getStatus, status)
                .orderByAsc(ProductDO::getSort)
                .orderByAsc(ProductDO::getId));
    }

    default List<ProductDO> selectListByIdsAndStatus(Collection<Long> ids, Integer status) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapperX<ProductDO>()
                .in(ProductDO::getId, ids)
                .eq(ProductDO::getStatus, status)
                .orderByAsc(ProductDO::getSort)
                .orderByAsc(ProductDO::getId));
    }

    default List<ProductDO> selectStoreNameList() {
        return selectList(new QueryWrapper<ProductDO>()
                .select("DISTINCT store_name"));
    }

    default Long selectCountByCategoryId(Long categoryId) {
        return selectCount(ProductDO::getCategoryId, categoryId);
    }

}
