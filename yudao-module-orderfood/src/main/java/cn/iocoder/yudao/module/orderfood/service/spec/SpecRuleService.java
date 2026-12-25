package cn.iocoder.yudao.module.orderfood.service.spec;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRulePageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRuleSaveReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.spec.SpecRuleDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 商品規格範本 Service 介面
 */
public interface SpecRuleService {

    /**
     * 新增商品規格範本
     */
    Long createSpecRule(@Valid SpecRuleSaveReqVO createReqVO);

    /**
     * 修改商品規格範本
     */
    void updateSpecRule(@Valid SpecRuleSaveReqVO updateReqVO);

    /**
     * 刪除商品規格範本
     */
    void deleteSpecRule(Long id);

    /**
     * 取得商品規格範本
     */
    SpecRuleDO getSpecRule(Long id);

    /**
     * 取得商品規格範本分頁
     */
    PageResult<SpecRuleDO> getSpecRulePage(SpecRulePageReqVO pageReqVO);

    /**
     * 取得商品規格範本精簡列表
     */
    List<SpecRuleDO> getSimpleSpecRuleList();

}
