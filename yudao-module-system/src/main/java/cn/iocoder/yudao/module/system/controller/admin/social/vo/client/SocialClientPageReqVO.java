package cn.iocoder.yudao.module.system.controller.admin.social.vo.client;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 社交客戶端分頁 Request VO")
@Data
public class SocialClientPageReqVO extends PageParam {

    @Schema(description = "應用名", example = "yudao商城")
    private String name;

    @Schema(description = "社交平台的型別，參見 SocialTypeEnum 列舉", example = "31")
    @InEnum(value = SocialTypeEnum.class, message = "社交平台的型別必須是 {value}")
    private Integer socialType;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", example = "2")
    @InEnum(value = UserTypeEnum.class, message = "使用者型別必須是 {value}")
    private Integer userType;

    @Schema(description = "客戶端編號", example = "145442115")
    private String clientId;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", example = "1")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

}
