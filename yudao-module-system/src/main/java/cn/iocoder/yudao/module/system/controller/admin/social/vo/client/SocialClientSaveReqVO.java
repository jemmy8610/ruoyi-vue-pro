package cn.iocoder.yudao.module.system.controller.admin.social.vo.client;

import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.social.SocialTypeEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

@Schema(description = "管理後臺 - 社交客戶端建立/修改 Request VO")
@Data
public class SocialClientSaveReqVO {

    @Schema(description = "編號", example = "27162")
    private Long id;

    @Schema(description = "應用名", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao商城")
    @NotNull(message = "應用名不能為空")
    private String name;

    @Schema(description = "社交平臺的型別，參見 SocialTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "31")
    @NotNull(message = "社交平臺的型別不能為空")
    @InEnum(SocialTypeEnum.class)
    private Integer socialType;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "使用者型別不能為空")
    @InEnum(UserTypeEnum.class)
    private Integer userType;

    @Schema(description = "客戶端編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "wwd411c69a39ad2e54")
    @NotNull(message = "客戶端編號不能為空")
    private String clientId;

    @Schema(description = "客戶端金鑰", requiredMode = Schema.RequiredMode.REQUIRED, example = "peter")
    @NotNull(message = "客戶端金鑰不能為空")
    private String clientSecret;

    @Schema(description = "授權方的網頁應用編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "2000045")
    private String agentId;

    @Schema(description = "publicKey 公鑰", example = "2000045")
    private String publicKey;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(CommonStatusEnum.class)
    private Integer status;

    @AssertTrue(message = "agentId 不能為空")
    @JsonIgnore
    public boolean isAgentIdValid() {
        // 如果是企業微信，必須填寫 agentId 屬性
        return ObjUtil.notEqual(socialType, SocialTypeEnum.WECHAT_ENTERPRISE.getType())
                || StrUtil.isNotEmpty(agentId);
    }

    @AssertTrue(message = "publicKey 不能為空")
    @JsonIgnore
    public boolean isPublicKeyValid() {
        // 如果是支付寶，必須填寫 publicKey 屬性
        return ObjUtil.notEqual(socialType, SocialTypeEnum.ALIPAY_MINI_PROGRAM.getType())
                || StrUtil.isNotEmpty(publicKey);
    }

}
