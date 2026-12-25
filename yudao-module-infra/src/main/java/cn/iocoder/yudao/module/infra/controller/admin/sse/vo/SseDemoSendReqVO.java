package cn.iocoder.yudao.module.infra.controller.admin.sse.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "管理後台 - SSE 演示訊息傳送 Request VO")
@Data
public class SseDemoSendReqVO {

    @Schema(description = "接收人編號，為空時傳送給所有管理員", example = "1")
    private Long toUserId;

    @Schema(description = "訊息內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "你好，SSE")
    @NotEmpty(message = "訊息內容不能為空")
    @Size(max = 500, message = "訊息內容不能超過 500 個字元")
    private String text;

}
