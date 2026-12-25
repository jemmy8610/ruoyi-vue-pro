package cn.iocoder.yudao.module.member.controller.admin.user.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.URL;
import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY;

/**
 * 會員使用者 Base VO，提供給新增、修改、詳細的子 VO 使用
 * 如果子 VO 存在差異的欄位，請不要新增到這裡，影響 Swagger 文件生成
 */
@Data
public class MemberUserBaseVO {

    @Schema(description = "手機號碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "15601691300")
    @NotNull(message = "手機號碼不能為空")
    private String mobile;

    @Schema(description = "狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "狀態不能為空")
    private Byte status;

    @Schema(description = "信箱", example = "member@iocoder.cn")
    @Email(message = "信箱格式不正確")
    @Size(max = 50, message = "信箱長度不能超過 50 個字元")
    private String email;

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "李四")
    @NotNull(message = "使用者暱稱不能為空")
    private String nickname;

    @Schema(description = "個人簡介", example = "熱愛閱讀與分享")
    @Size(max = 500, message = "個人簡介長度不能超過 500 個字元")
    private String introduction;

    @Schema(description = "頭像", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.iocoder.cn/x.png")
    @URL(message = "頭像必須是 URL 格式")
    private String avatar;

    @Schema(description = "使用者暱稱", example = "李四")
    private String name;

    @Schema(description = "使用者性別", example = "1")
    private Integer sex;

    @Schema(description = "所在地編號", example = "4371")
    private Long areaId;

    @Schema(description = "所在地全程", example = "上海上海市普陀區")
    private String areaName;

    @Schema(description = "出生日期", example = "2023-03-12")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY)
    private LocalDateTime birthday;

    @Schema(description = "會員備註", example = "我是小備註")
    private String mark;

    @Schema(description = "會員標籤", example = "[1, 2]")
    private List<Long> tagIds;

    @Schema(description = "會員等級編號", example = "1")
    private Long levelId;

    @Schema(description = "使用者分組編號", example = "1")
    private Long groupId;

}
