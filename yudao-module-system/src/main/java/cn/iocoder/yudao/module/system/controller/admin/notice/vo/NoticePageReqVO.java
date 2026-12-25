package cn.iocoder.yudao.module.system.controller.admin.notice.vo;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 通知公告分頁 Request VO")
@Data
public class NoticePageReqVO extends PageParam {

    @Schema(description = "通知公告名稱，模糊匹配", example = "芋道")
    private String title;

    @Schema(description = "展示狀態，參見 CommonStatusEnum 列舉類", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "展示狀態必須是 {value}")
    private Integer status;

}
