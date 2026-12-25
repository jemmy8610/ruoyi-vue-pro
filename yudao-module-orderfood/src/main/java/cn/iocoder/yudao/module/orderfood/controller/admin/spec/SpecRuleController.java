package cn.iocoder.yudao.module.orderfood.controller.admin.spec;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecItemVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRulePageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRuleRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo.SpecRuleSaveReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.spec.SpecRuleDO;
import cn.iocoder.yudao.module.orderfood.service.spec.SpecRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - 商品規格")
@RestController
@RequestMapping("/orderfood/spec-rule")
@Validated
public class SpecRuleController {

    @Resource
    private SpecRuleService specRuleService;

    @PostMapping("/create")
    @Operation(summary = "新增商品規格")
    @PreAuthorize("@ss.hasPermission('orderfood:spec-rule:create')")
    public CommonResult<Long> createSpecRule(@Valid @RequestBody SpecRuleSaveReqVO createReqVO) {
        return success(specRuleService.createSpecRule(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改商品規格")
    @PreAuthorize("@ss.hasPermission('orderfood:spec-rule:update')")
    public CommonResult<Boolean> updateSpecRule(@Valid @RequestBody SpecRuleSaveReqVO updateReqVO) {
        specRuleService.updateSpecRule(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除商品規格")
    @Parameter(name = "id", description = "編號", required = true)
    @PreAuthorize("@ss.hasPermission('orderfood:spec-rule:delete')")
    public CommonResult<Boolean> deleteSpecRule(@RequestParam("id") Long id) {
        specRuleService.deleteSpecRule(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "取得商品規格")
    @Parameter(name = "id", description = "編號", required = true, example = "1")
    @PreAuthorize("@ss.hasPermission('orderfood:spec-rule:query')")
    public CommonResult<SpecRuleRespVO> getSpecRule(@RequestParam("id") Long id) {
        return success(convertToRespVO(specRuleService.getSpecRule(id)));
    }

    @GetMapping("/list-all-simple")
    @Operation(summary = "取得商品規格精簡列表", description = "主要供商品編輯頁套用規格範本使用")
    public CommonResult<List<SpecRuleRespVO>> getSimpleSpecRuleList() {
        List<SpecRuleDO> list = specRuleService.getSimpleSpecRuleList();
        return success(CollectionUtils.convertList(list, this::convertToRespVO));
    }

    @GetMapping("/page")
    @Operation(summary = "取得商品規格分頁")
    @PreAuthorize("@ss.hasPermission('orderfood:spec-rule:query')")
    public CommonResult<PageResult<SpecRuleRespVO>> getSpecRulePage(@Valid SpecRulePageReqVO pageReqVO) {
        PageResult<SpecRuleDO> pageResult = specRuleService.getSpecRulePage(pageReqVO);
        return success(new PageResult<>(
                CollectionUtils.convertList(pageResult.getList(), this::convertToRespVO),
                pageResult.getTotal()));
    }

    private SpecRuleRespVO convertToRespVO(SpecRuleDO specRule) {
        if (specRule == null) {
            return null;
        }
        SpecRuleRespVO respVO = new SpecRuleRespVO();
        respVO.setId(specRule.getId());
        respVO.setRuleName(specRule.getRuleName());
        respVO.setRuleValue(JsonUtils.parseArray(specRule.getRuleValue(), SpecItemVO.class));
        respVO.setCreateTime(specRule.getCreateTime());
        return respVO;
    }

}
