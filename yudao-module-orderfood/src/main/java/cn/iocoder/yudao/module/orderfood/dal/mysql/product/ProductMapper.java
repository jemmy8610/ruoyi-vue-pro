package cn.iocoder.yudao.module.orderfood.dal.mysql.product;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.product.vo.ProductPageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.product.ProductDO;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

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

    default List<ProductDO> selectStoreNameList() {
        return selectList(new QueryWrapper<ProductDO>()
                .select("DISTINCT store_name"));
    }

    default Long selectCountByCategoryId(Long categoryId) {
        return selectCount(ProductDO::getCategoryId, categoryId);
    }

}
