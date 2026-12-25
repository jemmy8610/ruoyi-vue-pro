package cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "管理後台 - 商品規格分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class SpecRulePageReqVO extends PageParam {

    @Schema(description = "規格名稱", example = "手搖飲品規格")
    private String ruleName;

}
