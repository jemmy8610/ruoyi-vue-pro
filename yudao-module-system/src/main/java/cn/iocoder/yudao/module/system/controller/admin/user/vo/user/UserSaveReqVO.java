package cn.iocoder.yudao.module.system.controller.admin.user.vo.user;

import cn.hutool.core.util.ObjectUtil;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.framework.common.validation.Mobile;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import cn.iocoder.yudao.module.system.framework.operatelog.core.DeptParseFunction;
import cn.iocoder.yudao.module.system.framework.operatelog.core.PostParseFunction;
import cn.iocoder.yudao.module.system.framework.operatelog.core.SexParseFunction;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mzt.logapi.starter.annotation.DiffLogField;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import java.util.Set;

@Schema(description = "管理後台 - 使用者建立/修改 Request VO")
@Data
public class UserSaveReqVO {

    @Schema(description = "使用者編號", example = "1024")
    private Long id;

    @Schema(description = "使用者帳號", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @NotBlank(message = "使用者帳號不能為空")
    @Pattern(regexp = "^[a-zA-Z0-9]{4,30}$", message = "使用者帳號由 數字、字母 組成")
    @Size(min = 4, max = 30, message = "使用者帳號長度為 4-30 個字元")
    @DiffLogField(name = "使用者帳號")
    private String username;

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @Size(max = 30, message = "使用者暱稱長度不能超過30個字元")
    @DiffLogField(name = "使用者暱稱")
    private String nickname;

    @Schema(description = "備註", example = "我是一個使用者")
    @DiffLogField(name = "備註")
    private String remark;

    @Schema(description = "部門編號", example = "我是一個使用者")
    @DiffLogField(name = "部門", function = DeptParseFunction.NAME)
    private Long deptId;

    @Schema(description = "崗位編號陣列", example = "1")
    @DiffLogField(name = "崗位", function = PostParseFunction.NAME)
    private Set<Long> postIds;

    @Schema(description = "使用者信箱", example = "yudao@iocoder.cn")
    @Email(message = "信箱格式不正確")
    @Size(max = 50, message = "信箱長度不能超過 50 個字元")
    @DiffLogField(name = "使用者信箱")
    private String email;

    @Schema(description = "手機號碼", example = "15601691300")
    @Mobile
    @DiffLogField(name = "手機號碼")
    private String mobile;

    @Schema(description = "使用者性別，參見 SexEnum 列舉類", example = "1")
    @InEnum(value = SexEnum.class, message = "使用者性別必須是 {value}")
    @DiffLogField(name = "使用者性別", function = SexParseFunction.NAME)
    private Integer sex;

    @Schema(description = "使用者頭像", example = "https://www.iocoder.cn/xxx.png")
    @DiffLogField(name = "使用者頭像")
    private String avatar;

    // ========== 僅【建立】時，需要傳遞的欄位 ==========

    @Schema(description = "密碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @Length(min = 4, max = 16, message = "密碼長度為 4-16 位")
    private String password;

    @AssertTrue(message = "密碼不能為空")
    @JsonIgnore
    public boolean isPasswordValid() {
        return id != null // 修改時，不需要傳遞
                || (ObjectUtil.isAllNotEmpty(password)); // 新增時，必須都傳遞 password
    }

}
