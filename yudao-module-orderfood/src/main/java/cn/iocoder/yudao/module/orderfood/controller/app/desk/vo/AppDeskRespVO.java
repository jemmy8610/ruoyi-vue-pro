package cn.iocoder.yudao.module.orderfood.controller.app.desk.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "使用者 APP - 掃碼桌號資訊 Response VO")
@Data
public class AppDeskRespVO {

    @Schema(description = "桌號編號", example = "4")
    private Long id;

    @Schema(description = "所屬門店", example = "總店")
    private String storeName;

    @Schema(description = "桌號", example = "A1")
    private String number;

    @Schema(description = "桌號名稱", example = "窗邊雙人桌")
    private String name;

    @Schema(description = "樓層名稱（無樓層時為空）", example = "1F")
    private String floorName;

    @Schema(description = "桌號分類名稱", example = "雙人桌")
    private String categoryName;

}
