package cn.iocoder.yudao.module.infra.controller.admin.demo.demo03.normal.vo;

import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03.Demo03CourseDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03.Demo03GradeDO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 學生新增/修改 Request VO")
@Data
public class Demo03StudentNormalSaveReqVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "8525")
    private Long id;

    @Schema(description = "名字", requiredMode = Schema.RequiredMode.REQUIRED, example = "芋艿")
    @NotEmpty(message = "名字不能為空")
    private String name;

    @Schema(description = "性別", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "性別不能為空")
    private Integer sex;

    @Schema(description = "出生日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "出生日期不能為空")
    private LocalDateTime birthday;

    @Schema(description = "簡介", requiredMode = Schema.RequiredMode.REQUIRED, example = "隨便")
    @NotEmpty(message = "簡介不能為空")
    private String description;

    @Schema(description = "學生課程列表")
    private List<Demo03CourseDO> demo03Courses;

    @Schema(description = "學生班級")
    private Demo03GradeDO demo03Grade;

}