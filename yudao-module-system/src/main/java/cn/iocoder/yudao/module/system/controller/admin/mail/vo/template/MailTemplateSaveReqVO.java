package cn.iocoder.yudao.module.system.controller.admin.mail.vo.template;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 郵件範本建立/修改 Request VO")
@Data
public class MailTemplateSaveReqVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試名字")
    @NotNull(message = "名稱不能為空")
    private String name;

    @Schema(description = "範本編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "test")
    @NotNull(message = "範本編號不能為空")
    private String code;

    @Schema(description = "傳送的信箱帳號編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "傳送的信箱帳號編號不能為空")
    private Long accountId;

    @Schema(description = "傳送人名稱", example = "芋頭")
    private String nickname;

    @Schema(description = "標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "註冊成功")
    @NotEmpty(message = "標題不能為空")
    private String title;

    @Schema(description = "內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "你好，註冊成功啦")
    @NotEmpty(message = "內容不能為空")
    private String content;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "備註", example = "奧特曼")
    private String remark;

}
