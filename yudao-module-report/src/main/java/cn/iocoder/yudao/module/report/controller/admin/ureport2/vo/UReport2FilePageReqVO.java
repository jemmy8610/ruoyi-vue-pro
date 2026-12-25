package cn.iocoder.yudao.module.report.controller.admin.ureport2.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 管理後台 - UReport2 報表範本分頁 Request VO
 *
 * @author 芋道原始碼
 */
@Schema(description = "管理後台 - UReport2 報表範本分頁 Request VO")
@Data
public class UReport2FilePageReqVO extends PageParam {

    @Schema(description = "範本名稱，模糊匹配", example = "demo")
    private String name;

}
