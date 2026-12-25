package cn.iocoder.yudao.module.report.controller.admin.ajreport.report;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_REPORT_NOT_EXISTS;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.*;

/**
 * 管理後台 - AJ 報表看表入口
 *
 * 業務選單掛載的看表頁按編碼開啟報表時，先在這裡拿到報表的型別，再用對應型別的檢視器。
 * 報表的增刪改查在資料報表（AjDocumentController）、大屏報表（AjDashboardController）、列印範本（AjPrintController）各自的介面裡
 *
 * @author 芋道原始碼
 */
@Tag(name = "管理後台 - AJ 報表看表入口")
@RestController
@RequestMapping("/report/aj/report")
@Validated
public class AjReportController {

    @Resource
    private AjReportService reportService;
    @Resource
    private SecurityFrameworkService securityFrameworkService;

    @GetMapping("/get-by-code")
    @Operation(summary = "按編碼獲得 AJ 報表的基本資訊", description = "看表頁用：需要報表所屬功能域的檢視或設計許可權，並在報表的可見範圍內；只返回編號、編碼、名稱、型別、狀態，其餘欄位為空。列印範本走自己的介面")
    @Parameter(name = "code", description = "報表編碼", required = true, example = "sales_screen")
    public CommonResult<AjReportRespVO> getReportByCode(@RequestParam("code") String code) {
        // 1.1 報表不存在、是列印範本、沒有所屬功能域的許可權、已關閉且沒有設計許可權：統一按不存在處理，不區分原因
        AjReportDO report = reportService.getReportByCode(code);
        if (report == null || AjReportTypeEnum.PRINT_TYPES.contains(report.getType())) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        boolean screen = AjReportTypeEnum.SCREEN_TYPES.contains(report.getType());
        boolean design = securityFrameworkService.hasPermission(screen ? AJ_DASHBOARD_DESIGN : AJ_DOCUMENT_DESIGN);
        if (!design && !securityFrameworkService.hasPermission(screen ? AJ_DASHBOARD_QUERY : AJ_DOCUMENT_QUERY)) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        if (!design && !CommonStatusEnum.isEnable(report.getStatus())) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        // 1.2 可見範圍：列表已經讓同功能域的人知道這張報表存在，所以不在範圍內時提示沒有訪問許可權
        reportService.validateReportReadable(report);

        // 2. 只返回看表頁選檢視器用的欄位：可見範圍名單、版本號等不返回
        return success(new AjReportRespVO().setId(report.getId()).setCode(report.getCode())
                .setName(report.getName()).setType(report.getType()).setStatus(report.getStatus()));
    }

}
