package cn.iocoder.yudao.module.system.controller.admin.user.vo.profile;

import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;


@Schema(description = "管理後臺 - 使用者個人資訊更新 Request VO")
@Data
public class UserProfileUpdateReqVO {

    @Schema(description = "使用者暱稱", example = "芋艿")
    @Size(max = 30, message = "使用者暱稱長度不能超過 30 個字元")
    private String nickname;

    @Schema(description = "使用者郵箱", example = "yudao@iocoder.cn")
    @Email(message = "郵箱格式不正確")
    @Size(max = 50, message = "郵箱長度不能超過 50 個字元")
    private String email;

    @Schema(description = "手機號碼", example = "15601691300")
    @Length(min = 11, max = 11, message = "手機號長度必須 11 位")
    private String mobile;

    @Schema(description = "使用者性別，參見 SexEnum 列舉類", example = "1")
    @InEnum(value = SexEnum.class, message = "使用者性別必須是 {value}")
    private Integer sex;

    @Schema(description = "角色頭像", example = "https://www.iocoder.cn/1.png")
    @URL(message = "頭像地址格式不正確")
    private String avatar;

}
