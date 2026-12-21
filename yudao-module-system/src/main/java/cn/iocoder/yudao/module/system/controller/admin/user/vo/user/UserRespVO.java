package cn.iocoder.yudao.module.system.controller.admin.user.vo.user;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.system.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;
import java.util.Set;

@Schema(description = "管理後臺 - 使用者資訊 Response VO")
@Data
@ExcelIgnoreUnannotated
public class UserRespVO{

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("使用者編號")
    private Long id;

    @Schema(description = "使用者帳號", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @ExcelProperty("使用者名稱")
    private String username;

    @Schema(description = "使用者暱稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @ExcelProperty("使用者暱稱")
    private String nickname;

    @Schema(description = "備註", example = "我是一個使用者")
    private String remark;

    @Schema(description = "部門ID", example = "我是一個使用者")
    private Long deptId;
    @Schema(description = "部門名稱", example = "IT 部")
    @ExcelProperty("部門名稱")
    private String deptName;

    @Schema(description = "崗位編號陣列", example = "1")
    private Set<Long> postIds;

    @Schema(description = "使用者郵箱", example = "yudao@iocoder.cn")
    @ExcelProperty("使用者郵箱")
    private String email;

    @Schema(description = "手機號碼", example = "15601691300")
    @ExcelProperty("手機號碼")
    private String mobile;

    @Schema(description = "使用者性別，參見 SexEnum 列舉類", example = "1")
    @ExcelProperty(value = "使用者性別", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.USER_SEX)
    private Integer sex;

    @Schema(description = "使用者頭像", example = "https://www.iocoder.cn/xxx.png")
    private String avatar;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "帳號狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.COMMON_STATUS)
    private Integer status;

    @Schema(description = "最後登入 IP", requiredMode = Schema.RequiredMode.REQUIRED, example = "192.168.1.1")
    @ExcelProperty("最後登入IP")
    private String loginIp;

    @Schema(description = "最後登入時間", requiredMode = Schema.RequiredMode.REQUIRED, example = "時間戳格式")
    @ExcelProperty("最後登入時間")
    private LocalDateTime loginDate;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED, example = "時間戳格式")
    private LocalDateTime createTime;

}
