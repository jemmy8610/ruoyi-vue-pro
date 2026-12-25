package cn.iocoder.yudao.module.system.controller.admin.notify.vo.template;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後台 - 站內信範本建立/修改 Request VO")
@Data
public class NotifyTemplateSaveReqVO {

    @Schema(description = "ID", example = "1024")
    private Long id;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試範本")
    @NotEmpty(message = "範本名稱不能為空")
    private String name;

    @Schema(description = "範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "SEND_TEST")
    @NotNull(message = "範本編碼不能為空")
    private String code;

    @Schema(description = "範本型別，對應 system_notify_template_type 字典", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "範本型別不能為空")
    private Integer type;

    @Schema(description = "傳送人名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "土豆")
    @NotEmpty(message = "傳送人名稱不能為空")
    private String nickname;

    @Schema(description = "範本內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "我是範本內容")
    @NotEmpty(message = "範本內容不能為空")
    private String content;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "備註", example = "我是備註")
    private String remark;

}
