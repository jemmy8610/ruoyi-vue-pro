package cn.iocoder.yudao.module.system.controller.admin.sms.vo.template;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.sms.SmsTemplateTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後臺 - 簡訊模板建立/修改 Request VO")
@Data
public class SmsTemplateSaveReqVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "簡訊型別，參見 SmsTemplateTypeEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "簡訊型別不能為空")
    @InEnum(value = SmsTemplateTypeEnum.class, message = "簡訊型別必須是 {value}")
    private Integer type;

    @Schema(description = "開啟狀態，參見 CommonStatusEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "開啟狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "開啟狀態必須是 {value}")
    private Integer status;

    @Schema(description = "模板編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "test_01")
    @NotNull(message = "模板編碼不能為空")
    private String code;

    @Schema(description = "模板名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotNull(message = "模板名稱不能為空")
    private String name;

    @Schema(description = "模板內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "你好，{name}。你長的太{like}啦！")
    @NotNull(message = "模板內容不能為空")
    private String content;

    @Schema(description = "備註", example = "哈哈哈")
    private String remark;

    @Schema(description = "簡訊 API 的模板編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "4383920")
    @NotNull(message = "簡訊 API 的模板編號不能為空")
    private String apiTemplateId;

    @Schema(description = "簡訊渠道編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "簡訊渠道編號不能為空")
    private Long channelId;

}
