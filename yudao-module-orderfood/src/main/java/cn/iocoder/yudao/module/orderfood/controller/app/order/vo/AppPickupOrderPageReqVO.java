package cn.iocoder.yudao.module.orderfood.controller.app.order.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Schema(description = "使用者 APP - 自取訂單分頁 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class AppPickupOrderPageReqVO extends PageParam {

    @Schema(description = "訂單狀態（10 製作中 20 待取餐 30 已完成 60 已取消）", example = "10")
    private Integer status;

}
