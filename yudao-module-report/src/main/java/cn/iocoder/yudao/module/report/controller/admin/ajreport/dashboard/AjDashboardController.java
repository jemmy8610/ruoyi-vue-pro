package cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dashboard.AjDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - AJ 大屏")
@RestController
@RequestMapping("/report/aj/dashboard")
@Validated
public class AjDashboardController {

    @Resource
    private AjDashboardService dashboardService;
    @Resource
    private AjReportService reportService;

    @PostMapping("/create")
    @Operation(summary = "建立 AJ 大屏報表")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:create')")
    public CommonResult<Long> createDashboardReport(@Valid @RequestBody AjReportSaveReqVO createReqVO) {
        return success(reportService.createReport(createReqVO, AjReportTypeEnum.SCREEN_TYPES));
    }

    @PutMapping("/update")
    @Operation(summary = "修改 AJ 大屏報表", description = "基本資訊、可見範圍；必須帶版本號")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:update')")
    public CommonResult<Boolean> updateDashboardReport(@Valid @RequestBody AjReportSaveReqVO updateReqVO) {
        reportService.updateReport(updateReqVO, AjReportTypeEnum.SCREEN_TYPES);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除 AJ 大屏報表", description = "邏輯刪除，同時撤銷它的全部分享；刪除後同編碼可以重新建立")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:delete')")
    public CommonResult<Boolean> deleteDashboardReport(@RequestParam("id") Long id) {
        reportService.deleteReport(id, AjReportTypeEnum.SCREEN_TYPES);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批次刪除 AJ 大屏報表")
    @Parameter(name = "ids", description = "編號陣列", required = true)
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:delete')")
    public CommonResult<Boolean> deleteDashboardReportList(@RequestParam("ids") List<Long> ids) {
        reportService.deleteReportList(ids, AjReportTypeEnum.SCREEN_TYPES);
        return success(true);
    }

    @PostMapping("/copy")
    @Operation(summary = "複製 AJ 大屏報表", description = "基本資訊、可見範圍、設計內容一起復制；分享不復制")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:create')")
    public CommonResult<Long> copyDashboardReport(@Valid @RequestBody AjReportCopyReqVO copyReqVO) {
        return success(reportService.copyReport(copyReqVO, AjReportTypeEnum.SCREEN_TYPES));
    }

    @GetMapping("/get")
    @Operation(summary = "獲得 AJ 大屏報表的基本資訊", description = "基本資訊、可見範圍；不含設計內容")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:dashboard:query', 'report:aj:dashboard:update', 'report:aj:dashboard:design')")
    public CommonResult<AjReportRespVO> getDashboardReport(@RequestParam("id") Long id) {
        AjReportDO report = reportService.getReport(id, AjReportTypeEnum.SCREEN_TYPES);
        if (report == null) {
            return success(null);
        }
        reportService.validateReportReadable(report);
        return success(BeanUtils.toBean(report, AjReportRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "獲得 AJ 大屏報表分頁", description = "不按可見範圍過濾；只含列表展示的欄位")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:dashboard:query', 'report:aj:dashboard:design')")
    public CommonResult<PageResult<AjReportRespVO>> getDashboardReportPage(@Valid AjReportPageReqVO pageReqVO) {
        return success(BeanUtils.toBean(reportService.getReportPage(pageReqVO, AjReportTypeEnum.SCREEN_TYPES), AjReportRespVO.class));
    }

    @GetMapping("/get-design")
    @Operation(summary = "獲得 AJ 大屏的設計內容", description = "報表目錄裡沒有該編碼時，返回所有屬性為空的物件；大屏尚未儲存時 content 為空")
    @Parameter(name = "reportCode", description = "報表編碼", required = true, example = "sales_screen")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:dashboard:query', 'report:aj:dashboard:design')")
    public CommonResult<AjDashboardDesignRespVO> getDashboardDesign(@RequestParam("reportCode") String reportCode) {
        return success(dashboardService.getDashboardDesign(reportCode));
    }

    @PutMapping("/design")
    @Operation(summary = "儲存 AJ 大屏的設計內容", description = "整組替換該報表的全部元件；帶主表版本號做樂觀鎖，返回儲存後的版本號")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:design')")
    public CommonResult<Integer> designDashboard(@Valid @RequestBody AjDashboardDesignReqVO reqVO) {
        return success(dashboardService.designDashboard(reqVO));
    }

    @PostMapping("/get-data")
    @Operation(summary = "取得 AJ 大屏單個圖層的資料", description = "返回資料行陣列（同源）")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:dashboard:query', 'report:aj:dashboard:design')")
    public CommonResult<List<Map<String, Object>>> getChartData(@RequestBody AjDashboardGetDataReqVO reqVO) {
        return success(dashboardService.getChartDataList(reqVO));
    }

    @PostMapping("/get-data-page")
    @Operation(summary = "分頁取得 AJ 大屏表格元件的資料",
            description = "只支援表格元件；contextData 帶 pageNo、pageSize，返回當頁資料行和真實總數，不補全時間軸")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:dashboard:query', 'report:aj:dashboard:design')")
    public CommonResult<PageResult<Map<String, Object>>> getChartDataPage(@RequestBody AjDashboardGetDataReqVO reqVO) {
        return success(dashboardService.getChartDataPage(reqVO));
    }

    @GetMapping("/export")
    @Operation(summary = "匯出 AJ 大屏", description = "返回 ZIP 檔案流")
    @Parameter(name = "reportCode", description = "報表編碼", required = true, example = "sales_screen")
    @Parameter(name = "showDataSet", description = "0 不含資料集；預設 1 含資料集，保留引用、不帶定義；2 完整包，附帶資料集定義，另需資料集查詢許可權", example = "1")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:export')")
    public void exportDashboard(@RequestParam("reportCode") String reportCode,
                                @RequestParam(value = "showDataSet", required = false, defaultValue = "1") Integer showDataSet,
                                HttpServletResponse response) throws IOException {
        byte[] content = dashboardService.exportDashboard(reportCode, showDataSet);
        ServletUtils.writeAttachment(response, reportCode + ".zip", content);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "匯入 AJ 大屏", description = "覆蓋指定報表的設計；帶資料集定義時另需資料集新增許可權，含指令碼時還需指令碼許可權")
    @PreAuthorize("@ss.hasPermission('report:aj:dashboard:import')")
    public CommonResult<Boolean> importDashboard(@RequestParam("reportCode") String reportCode,
                                                 @RequestParam("file") MultipartFile file) {
        dashboardService.importDashboard(reportCode, file);
        return success(true);
    }

}
