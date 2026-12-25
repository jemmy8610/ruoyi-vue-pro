package cn.iocoder.yudao.module.orderfood.dal.mysql.spec;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRulePageReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.spec.SpecRuleDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 商品規格範本 Mapper
 */
@Mapper
public interface SpecRuleMapper extends BaseMapperX<SpecRuleDO> {

    default PageResult<SpecRuleDO> selectPage(SpecRulePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<SpecRuleDO>()
                .likeIfPresent(SpecRuleDO::getRuleName, reqVO.getRuleName())
                .orderByDesc(SpecRuleDO::getId));
    }

    default List<SpecRuleDO> selectSimpleList() {
        return selectList(new LambdaQueryWrapperX<SpecRuleDO>()
                .orderByAsc(SpecRuleDO::getId));
    }

}
