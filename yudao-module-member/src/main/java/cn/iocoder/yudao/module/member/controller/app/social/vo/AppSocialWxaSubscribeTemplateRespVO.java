package cn.iocoder.yudao.module.member.controller.app.social.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "使用者 APP - 獲得小程式訂閱範本 Response VO")
@Data
public class AppSocialWxaSubscribeTemplateRespVO {

    @Schema(description = "範本編號", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "9Aw5ZV1j9xdWTFEkqCpZ7mIBbSC34khK55OtzUPl0rU")
    private String id;

    @Schema(description = "範本標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "訂單支付通知")
    private String title;

    @Schema(description = "範本內容", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "{ {result.DATA} }\\n\\n領獎金額:{ {withdrawMoney.DATA} }\\n領獎時間:    { {withdrawTime.DATA} }")
    private String content;

    @Schema(description = "範本內容示例", requiredMode = Schema.RequiredMode.REQUIRED, example = "下單時間:2016年8月8日")
    private String example;

    @Schema(description = "範本型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    private Integer type; // 2 為一次性訂閱，3 為長期訂閱

}
