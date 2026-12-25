package cn.iocoder.yudao.module.system.api.notify.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Data
public class NotifyTemplateReqDTO {

    @NotEmpty(message = "範本名稱不能為空")
    private String name;

    @NotNull(message = "範本編碼不能為空")
    private String code;

    @NotNull(message = "範本型別不能為空")
    private Integer type;

    @NotEmpty(message = "傳送人名稱不能為空")
    private String nickname;

    @NotEmpty(message = "範本內容不能為空")
    private String content;

    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    private String remark;

}
