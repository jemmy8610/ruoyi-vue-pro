package cn.iocoder.yudao.module.orderfood.controller.app.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "使用者 APP - 建立自取訂單 Request VO")
@Data
public class AppPickupOrderCreateReqVO {

    @Schema(description = "購買品項列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "請選擇商品")
    @Size(max = 50, message = "單筆訂單品項不可超過 50 項")
    @Valid
    private List<Item> items;

    @Schema(description = "畫面顯示的應付金額（由後端重新計算比對）", requiredMode = Schema.RequiredMode.REQUIRED, example = "265.00")
    @NotNull(message = "應付金額不能為空")
    @DecimalMin(value = "0.00", message = "應付金額格式錯誤")
    @Digits(integer = 8, fraction = 2, message = "應付金額格式錯誤")
    private BigDecimal payPrice;

    @Schema(description = "訂單備註", example = "去冰")
    @Size(max = 200, message = "訂單備註長度不可超過 200 字")
    private String remark;

    @Schema(description = "桌號編號（掃碼堂食點餐時傳入，後端校驗門店與狀態）", example = "4")
    private Long deskId;

    @Data
    public static class Item {

        @Schema(description = "商品編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "商品編號不能為空")
        private Long productId;

        @Schema(description = "所選規格列表（單規格商品固定傳 [\"預設規格\"]）", requiredMode = Schema.RequiredMode.REQUIRED, example = "[\"大杯\", \"微糖\"]")
        @NotEmpty(message = "請選擇商品規格")
        private List<@NotBlank(message = "規格選項不能為空") String> specs;

        @Schema(description = "購買數量", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
        @NotNull(message = "商品數量不能為空")
        @Min(value = 1, message = "商品數量必須大於 0")
        @Max(value = 99, message = "單項商品數量不可超過 99")
        private Integer quantity;

    }

}
