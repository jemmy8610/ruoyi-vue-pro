package cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.client;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.oauth2.OAuth2GrantTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "管理後臺 - OAuth2 客戶端建立/修改 Request VO")
@Data
public class OAuth2ClientSaveReqVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "客戶端編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "tudou")
    @NotNull(message = "客戶端編號不能為空")
    private String clientId;

    @Schema(description = "客戶端金鑰", requiredMode = Schema.RequiredMode.REQUIRED, example = "fan")
    @NotNull(message = "客戶端金鑰不能為空")
    private String secret;

    @Schema(description = "應用名", requiredMode = Schema.RequiredMode.REQUIRED, example = "土豆")
    @NotNull(message = "應用名不能為空")
    private String name;

    @Schema(description = "應用圖示", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.iocoder.cn/xx.png")
    @NotNull(message = "應用圖示不能為空")
    @URL(message = "應用圖示的地址不正確")
    private String logo;

    @Schema(description = "應用描述", example = "我是一個應用")
    private String description;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "訪問令牌的有效期", requiredMode = Schema.RequiredMode.REQUIRED, example = "8640")
    @NotNull(message = "訪問令牌的有效期不能為空")
    private Integer accessTokenValiditySeconds;

    @Schema(description = "重新整理令牌的有效期", requiredMode = Schema.RequiredMode.REQUIRED, example = "8640000")
    @NotNull(message = "重新整理令牌的有效期不能為空")
    private Integer refreshTokenValiditySeconds;

    @Schema(description = "可重定向的 URI 地址", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.iocoder.cn")
    @NotNull(message = "可重定向的 URI 地址不能為空")
    private List<@NotEmpty(message = "重定向的 URI 不能為空") @URL(message = "重定向的 URI 格式不正確") String> redirectUris;

    @Schema(description = "授權型別，參見 OAuth2GrantTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "password")
    @NotNull(message = "授權型別不能為空")
    @InEnum(value = OAuth2GrantTypeEnum.class, message = "授權型別包含不支援的值")
    private List<String> authorizedGrantTypes;

    @Schema(description = "授權範圍", example = "user_info")
    private List<String> scopes;

    @Schema(description = "自動透過的授權範圍", example = "user_info")
    private List<String> autoApproveScopes;

    @Schema(description = "許可權", example = "system:user:query")
    private List<String> authorities;

    @Schema(description = "資源", example = "1024")
    private List<String> resourceIds;

    @Schema(description = "附加資訊", example = "{yunai: true}")
    private String additionalInformation;

    @AssertTrue(message = "附加資訊必須是 JSON 格式")
    public boolean isAdditionalInformationJson() {
        return StrUtil.isEmpty(additionalInformation) || JsonUtils.isJson(additionalInformation);
    }

}
