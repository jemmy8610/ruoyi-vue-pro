package cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.client;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import cn.iocoder.yudao.framework.common.pojo.PageParam;

@Schema(description = "管理後台 - OAuth2 客戶端分頁 Request VO")
@Data
public class OAuth2ClientPageReqVO extends PageParam {

    @Schema(description = "應用名，模糊匹配", example = "土豆")
    private String name;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

}
