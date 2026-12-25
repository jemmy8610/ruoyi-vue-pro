package cn.iocoder.yudao.module.report.controller.admin.ajreport.print;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetCodeRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.service.ajreport.print.AjPrintService;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - AJ 列印範本")
@RestController
@RequestMapping("/report/aj/print")
@Validated
public class AjPrintController {

    @Resource
    private AjPrintService printService;

    @PostMapping("/create")
    @Operation(summary = "建立列印範本")
    @PreAuthorize("@ss.hasPermission('report:aj:print:create')")
    public CommonResult<Long> createPrint(@Valid @RequestBody AjPrintSaveReqVO createReqVO) {
        return success(printService.createPrint(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改列印範本的基本資訊", description = "名稱、備註；必須帶版本號。版式、關聯的資料集在儲存設計的介面裡改")
    @PreAuthorize("@ss.hasPermission('report:aj:print:update')")
    public CommonResult<Boolean> updatePrint(@Valid @RequestBody AjPrintSaveReqVO updateReqVO) {
        printService.updatePrint(updateReqVO);
        return success(true);
    }

    @PutMapping("/design")
    @Operation(summary = "儲存列印範本的設計內容", description = "版式內容、關聯的資料集；必須帶版本號，返回儲存後的版本號")
    @PreAuthorize("@ss.hasPermission('report:aj:print:design')")
    public CommonResult<Integer> designPrint(@Valid @RequestBody AjPrintDesignReqVO reqVO) {
        return success(printService.designPrint(reqVO));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除列印範本")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:print:delete')")
    public CommonResult<Boolean> deletePrint(@RequestParam("id") Long id) {
        printService.deletePrint(id);
        return success(true);
    }

    @PostMapping("/copy")
    @Operation(summary = "複製列印範本", description = "內容同源，使用新編碼、新名稱；會讀取源範本版式，需同時有檢視或設計許可權")
    @PreAuthorize("@ss.hasPermission('report:aj:print:create') && @ss.hasAnyPermissions('report:aj:print:query', 'report:aj:print:design')")
    public CommonResult<Long> copyPrint(@Valid @RequestBody AjPrintCopyReqVO copyReqVO) {
        return success(printService.copyPrint(copyReqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "獲得列印範本")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:print:query', 'report:aj:print:design')")
    public CommonResult<AjPrintRespVO> getPrint(@RequestParam("id") Long id) {
        return success(printService.getPrint(id));
    }

    @GetMapping("/get-by-code")
    @Operation(summary = "按編碼獲得列印範本", description = "業務頁列印用：登入即可，同租戶按編碼精確匹配，只取開啟的列印範本")
    @Parameter(name = "code", description = "範本編碼", required = true, example = "wm_barcode_label")
    public CommonResult<AjPrintRespVO> getPrintByCode(@RequestParam("code") String code) {
        return success(printService.getPrintByCode(code));
    }

    @GetMapping("/page")
    @Operation(summary = "獲得列印範本分頁", description = "不按可見範圍過濾；只含列表展示的欄位，與大屏、文件列表一致")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:print:query', 'report:aj:print:design')")
    public CommonResult<PageResult<AjReportRespVO>> getPrintPage(@Valid AjReportPageReqVO pageReqVO) {
        return success(printService.getPrintPage(pageReqVO));
    }

    @GetMapping("/get-data-set")
    @Operation(summary = "獲得列印範本關聯的資料集", description = "最少披露：欄位、查詢引數，不含 query、指令碼；未關聯、資料集已刪除時返回空")
    @Parameter(name = "id", description = "範本編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:print:query', 'report:aj:print:design')")
    public CommonResult<AjDataSetCodeRespVO> getPrintDataSet(@RequestParam("id") Long id) {
        return success(printService.getPrintDataSet(id));
    }

    @PostMapping("/data")
    @Operation(summary = "按列印範本關聯的資料集取數", description = "後台預覽、列印用：資料集取自庫裡儲存的範本，"
            + "查詢引數只取該資料集宣告過的；返回已經過資料轉換的資料行")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:print:query', 'report:aj:print:design')")
    public CommonResult<List<JSONObject>> getPrintData(@Valid @RequestBody AjPrintDataReqVO reqVO) {
        return success(printService.getPrintData(reqVO));
    }

}
