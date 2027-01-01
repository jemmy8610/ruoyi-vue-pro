package cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "管理後台 - 桌號分類分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class DeskCategoryPageReqVO extends PageParam {

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "分類名稱", example = "雙人桌")
    private String name;

    @Schema(description = "開啟狀態（0 開啟 1 關閉）", example = "0")
    private Integer status;

}
