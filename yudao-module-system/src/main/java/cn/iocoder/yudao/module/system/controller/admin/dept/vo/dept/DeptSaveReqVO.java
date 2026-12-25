package cn.iocoder.yudao.module.system.controller.admin.dept.vo.dept;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "管理後台 - 部門建立/修改 Request VO")
@Data
public class DeptSaveReqVO {

    @Schema(description = "部門編號", example = "1024")
    private Long id;

    @Schema(description = "部門名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋道")
    @NotBlank(message = "部門名稱不能為空")
    @Size(max = 30, message = "部門名稱長度不能超過 30 個字元")
    private String name;

    @Schema(description = "父部門 ID", example = "1024")
    private Long parentId;

    @Schema(description = "顯示順序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "顯示順序不能為空")
    private Integer sort;

    @Schema(description = "負責人的使用者編號", example = "2048")
    private Long leaderUserId;

    @Schema(description = "聯絡電話", example = "15601691000")
    @Size(max = 11, message = "聯絡電話長度不能超過11個字元")
    private String phone;

    @Schema(description = "信箱", example = "yudao@iocoder.cn")
    @Email(message = "信箱格式不正確")
    @Size(max = 50, message = "信箱長度不能超過 50 個字元")
    private String email;

    @Schema(description = "狀態,見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "修改狀態必須是 {value}")
    private Integer status;

}
