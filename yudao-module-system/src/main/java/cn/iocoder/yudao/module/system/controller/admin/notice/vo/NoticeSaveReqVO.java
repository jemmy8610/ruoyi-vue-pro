package cn.iocoder.yudao.module.system.controller.admin.notice.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.notice.NoticeTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - 通知公告建立/修改 Request VO")
@Data
public class NoticeSaveReqVO {

    @Schema(description = "崗位公告編號", example = "1024")
    private Long id;

    @Schema(description = "公告標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "小博主")
    @NotBlank(message = "公告標題不能為空")
    @Size(max = 50, message = "公告標題不能超過50個字元")
    private String title;

    @Schema(description = "公告型別，參見 NoticeTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "公告型別不能為空")
    @InEnum(value = NoticeTypeEnum.class, message = "公告型別必須是 {value}")
    private Integer type;

    @Schema(description = "公告內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "半生編碼")
    private String content;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

}
