package cn.iocoder.yudao.module.report.controller.admin.ajreport.document;

import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentPreviewReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.service.ajreport.document.AjDocumentService;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

import static cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理後台 - AJ 資料報表")
@RestController
@RequestMapping("/report/aj/document")
@Validated
public class AjDocumentController {

    @Resource
    private AjDocumentService documentService;

    // ========== 基本資訊 ==========

    @PostMapping("/create")
    @Operation(summary = "建立 AJ 資料報表")
    @PreAuthorize("@ss.hasPermission('report:aj:document:create')")
    public CommonResult<Long> createDocument(@Valid @RequestBody AjReportSaveReqVO createReqVO) {
        return success(documentService.createDocument(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改 AJ 資料報表", description = "基本資訊、可見範圍；必須帶版本號")
    @PreAuthorize("@ss.hasPermission('report:aj:document:update')")
    public CommonResult<Boolean> updateDocument(@Valid @RequestBody AjReportSaveReqVO updateReqVO) {
        documentService.updateDocument(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除 AJ 資料報表", description = "邏輯刪除，同時撤銷它的全部分享；刪除後同編碼可以重新建立")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:document:delete')")
    public CommonResult<Boolean> deleteDocument(@RequestParam("id") Long id) {
        documentService.deleteDocument(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批次刪除 AJ 資料報表")
    @Parameter(name = "ids", description = "編號陣列", required = true)
    @PreAuthorize("@ss.hasPermission('report:aj:document:delete')")
    public CommonResult<Boolean> deleteDocumentList(@RequestParam("ids") List<Long> ids) {
        documentService.deleteDocumentList(ids);
        return success(true);
    }

    @PostMapping("/copy")
    @Operation(summary = "複製 AJ 資料報表", description = "基本資訊、可見範圍、設計內容一起復制；分享不復制")
    @PreAuthorize("@ss.hasPermission('report:aj:document:create')")
    public CommonResult<Long> copyDocument(@Valid @RequestBody AjReportCopyReqVO copyReqVO) {
        return success(documentService.copyDocument(copyReqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "獲得 AJ 資料報表", description = "基本資訊、可見範圍；不含設計內容")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:document:query', 'report:aj:document:update', 'report:aj:document:design')")
    public CommonResult<AjReportRespVO> getDocument(@RequestParam("id") Long id) {
        return success(documentService.getDocument(id));
    }

    @GetMapping("/page")
    @Operation(summary = "獲得 AJ 資料報表分頁", description = "不按可見範圍過濾；只含列表展示的欄位")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:document:query', 'report:aj:document:design')")
    public CommonResult<PageResult<AjReportRespVO>> getDocumentPage(@Valid AjReportPageReqVO pageReqVO) {
        return success(documentService.getDocumentPage(pageReqVO));
    }

    @GetMapping("/get-design")
    @Operation(summary = "獲得 AJ 資料報表的設計內容",
            description = "始終帶報表編號、型別和版本號；還沒儲存過內容時只返回報表編號、編碼、名稱、型別、版本號；報表不存在或不是資料報表時返回空")
    @Parameter(name = "reportCode", description = "報表編碼", required = true, example = "excel_demo")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:document:query', 'report:aj:document:design')")
    public CommonResult<AjDocumentDesignRespVO> getDocumentDesign(@RequestParam("reportCode") String reportCode) {
        return success(documentService.getDocumentDesign(reportCode));
    }

    @PutMapping("/design")
    @Operation(summary = "儲存 AJ 資料報表的設計內容",
            description = "帶報表編號和版本號，版本號與庫裡不一致時拒絕；內容按庫裡報表的型別驗證；返回儲存後的版本號")
    @PreAuthorize("@ss.hasPermission('report:aj:document:design')")
    public CommonResult<Integer> designDocument(@Valid @RequestBody AjDocumentDesignReqVO reqVO) {
        return success(documentService.designDocument(reqVO));
    }

    @PostMapping("/preview")
    @Operation(summary = "預覽 AJ 資料報表",
            description = "服務端把資料集資料填進庫裡儲存的內容，返回填好資料的快照；PDF 報表由瀏覽器按快照生成 PDF")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:document:query', 'report:aj:document:design')")
    public CommonResult<AjDocumentDesignRespVO> previewDocument(@Valid @RequestBody AjDocumentPreviewReqVO reqVO) {
        return success(documentService.previewDocument(reqVO));
    }

    @PostMapping("/import")
    @Operation(summary = "匯入檔案為 AJ 資料報表的設計內容",
            description = "服務端把 xlsx、docx、PDF 檔案轉成對應型別的快照返回，並返回不保留、降級、去掉的內容；只做轉換，不儲存")
    @Parameters({
            @Parameter(name = "type", description = "要轉成哪種報表的內容：excel、word、pdf", required = true, example = "excel"),
            @Parameter(name = "file", description = "檔案：excel 傳 xlsx，word 傳 docx，pdf 傳 PDF", required = true)
    })
    @PreAuthorize("@ss.hasPermission('report:aj:document:design')")
    public CommonResult<AjDocumentImportRespVO> importDocument(@RequestParam("type") String type,
                                                               @RequestParam("file") MultipartFile file) throws IOException {
        return success(documentService.importDocument(type, file.getBytes(), file.getOriginalFilename()));
    }

    @PostMapping("/export")
    @Operation(summary = "匯出 AJ 資料報表",
            description = "返回檔案流，內容同預覽。Excel 報表按 exportType 匯出 xlsx、PDF、Word（docx）；Word 報表匯出 docx，PDF 報表匯出 PDF")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:document:query', 'report:aj:document:design')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportDocument(@Valid @RequestBody AjDocumentPreviewReqVO reqVO, HttpServletResponse response) throws IOException {
        AjDocumentExportBO file = documentService.exportDocument(reqVO);
        ServletUtils.writeAttachment(response, file.getFileName(), file.getContentType(), file.getContent());
    }

    @PostMapping("/print")
    @Operation(summary = "列印 AJ 資料報表", description = "返回 PDF 檔案流（inline），內容同預覽；許可權、取數同匯出。目前只有 Word 報表支援")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:document:query', 'report:aj:document:design')")
    @ApiAccessLog(operateType = EXPORT)
    public void printDocument(@Valid @RequestBody AjDocumentPreviewReqVO reqVO, HttpServletResponse response) throws IOException {
        AjDocumentExportBO file = documentService.printDocument(reqVO);
        ServletUtils.writeInline(response, file.getFileName(), file.getContentType(), file.getContent());
    }

}
