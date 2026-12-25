package cn.iocoder.yudao.module.orderfood.service.spec;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRulePageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRuleSaveReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.spec.SpecRuleDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.spec.SpecRuleMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.Collections;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.SPEC_RULE_NOT_EXISTS;

/**
 * 商品規格範本 Service 實作類
 */
@Service
@Validated
public class SpecRuleServiceImpl implements SpecRuleService {

    @Resource
    private SpecRuleMapper specRuleMapper;

    @Override
    public Long createSpecRule(SpecRuleSaveReqVO createReqVO) {
        SpecRuleDO specRule = SpecRuleDO.builder()
                .ruleName(createReqVO.getRuleName())
                .ruleValue(JsonUtils.toJsonString(
                        createReqVO.getRuleValue() != null ? createReqVO.getRuleValue() : Collections.emptyList()))
                .build();
        specRuleMapper.insert(specRule);
        return specRule.getId();
    }

    @Override
    public void updateSpecRule(SpecRuleSaveReqVO updateReqVO) {
        validateSpecRuleExists(updateReqVO.getId());
        SpecRuleDO updateObj = SpecRuleDO.builder()
                .id(updateReqVO.getId())
                .ruleName(updateReqVO.getRuleName())
                .ruleValue(JsonUtils.toJsonString(
                        updateReqVO.getRuleValue() != null ? updateReqVO.getRuleValue() : Collections.emptyList()))
                .build();
        specRuleMapper.updateById(updateObj);
    }

    @Override
    public void deleteSpecRule(Long id) {
        validateSpecRuleExists(id);
        specRuleMapper.deleteById(id);
    }

    @Override
    public SpecRuleDO getSpecRule(Long id) {
        return specRuleMapper.selectById(id);
    }

    @Override
    public PageResult<SpecRuleDO> getSpecRulePage(SpecRulePageReqVO pageReqVO) {
        return specRuleMapper.selectPage(pageReqVO);
    }

    @Override
    public List<SpecRuleDO> getSimpleSpecRuleList() {
        return specRuleMapper.selectSimpleList();
    }

    private void validateSpecRuleExists(Long id) {
        if (id == null || specRuleMapper.selectById(id) == null) {
            throw exception(SPEC_RULE_NOT_EXISTS);
        }
    }

}
