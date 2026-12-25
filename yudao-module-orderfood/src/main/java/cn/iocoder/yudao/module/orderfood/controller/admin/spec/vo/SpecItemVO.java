package cn.iocoder.yudao.module.orderfood.controller.admin.spec.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Schema(description = "管理後台 - 商品規格項目 VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SpecItemVO {

    @Schema(description = "規格組名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "甜度")
    private String value;

    @Schema(description = "規格屬性值列表", requiredMode = Schema.RequiredMode.REQUIRED, example = "[\"全糖\", \"微糖\"]")
    private List<String> detail;

}
