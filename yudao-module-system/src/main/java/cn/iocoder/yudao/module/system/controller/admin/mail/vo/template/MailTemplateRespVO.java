package cn.iocoder.yudao.module.system.controller.admin.mail.vo.template;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 郵件末班 Response VO")
@Data
public class MailTemplateRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試名字")
    private String name;

    @Schema(description = "範本編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "test")
    private String code;

    @Schema(description = "傳送的信箱帳號編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long accountId;

    @Schema(description = "傳送人名稱", example = "芋頭")
    private String nickname;

    @Schema(description = "標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "註冊成功")
    private String title;

    @Schema(description = "內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "你好，註冊成功啦")
    private String content;

    @Schema(description = "引數陣列", example = "name,code")
    private List<String> params;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Integer status;

    @Schema(description = "備註", example = "奧特曼")
    private String remark;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
