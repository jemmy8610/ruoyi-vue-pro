package cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.token;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 訪問權杖分頁 Request VO")
@Data
public class OAuth2AccessTokenPageReqVO extends PageParam {

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "666")
    private Long userId;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @InEnum(value = UserTypeEnum.class, message = "使用者型別必須是 {value}")
    private Integer userType;

    @Schema(description = "客戶端編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    private String clientId;

}
