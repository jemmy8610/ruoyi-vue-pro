package cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant;

import cn.hutool.core.util.ObjectUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 租戶建立/修改 Request VO")
@Data
public class TenantSaveReqVO {

    @Schema(description = "租戶編號", example = "1024")
    private Long id;

    @Schema(description = "租戶名", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @NotNull(message = "租戶名不能為空")
    private String name;

    @Schema(description = "聯絡人", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @NotNull(message = "聯絡人不能為空")
    private String contactName;

    @Schema(description = "聯絡手機", example = "15601691300")
    private String contactMobile;

    @Schema(description = "租戶狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "租戶狀態")
    @InEnum(value = CommonStatusEnum.class, message = "租戶狀態必須是 {value}")
    private Integer status;

    @Schema(description = "繫結域名陣列", example = "https://www.iocoder.cn")
    private List<String> websites;

    @Schema(description = "租戶套餐編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "租戶套餐編號不能為空")
    private Long packageId;

    @Schema(description = "過期時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "過期時間不能為空")
    private LocalDateTime expireTime;

    @Schema(description = "帳號數量", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "帳號數量不能為空")
    private Integer accountCount;

    // ========== 僅【建立】時，需要傳遞的欄位 ==========

    @Schema(description = "使用者帳號", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @Pattern(regexp = "^[a-zA-Z0-9]{4,30}$", message = "使用者帳號由 數字、字母 組成")
    @Size(min = 4, max = 30, message = "使用者帳號長度為 4-30 個字元")
    private String username;

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @Length(min = 4, max = 16, message = "密碼長度為 4-16 位")
    private String password;

    @AssertTrue(message = "使用者帳號、密碼不能為空")
    @JsonIgnore
    public boolean isUsernameValid() {
        return id != null // 修改時，不需要傳遞
                || (ObjectUtil.isAllNotEmpty(username, password)); // 新增時，必須都傳遞 username、password
    }

}
