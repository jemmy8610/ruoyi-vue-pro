package cn.iocoder.yudao.module.report.controller.admin.ajreport.share;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareDocumentRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareInfoRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjSharePrintReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjSharePrintRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.document.AjDocumentService;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import cn.iocoder.yudao.module.report.service.ajreport.print.AjPrintService;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareAccessService;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.report.framework.ajreport.config.AjReportProperties.SHARE_TOKEN_HEADER_PLACEHOLDER;

/**
 * 匿名訪問 - AJ 報表分享
 *
 * 不需要登入：先用分享編碼（和分享碼）換取訪問權杖，再帶著請求頭訪問（yudao.report.ajreport.share.token-header，預設 Aj-Share-Token）。
 * 匿名請求沒有可信的租戶：按庫裡的分享記錄定位租戶（不採用請求頭的租戶編號），驗證租戶可用後切換到該租戶，
 * 在同一租戶上下文裡完成詳情、分享碼驗證、取數、匯出，結束後恢復呼叫方的上下文；任何驗證失敗統一返回「連結已失效」
 *
 * 資料報表（Excel、Word、PDF）共用 document 開頭的四個匿名介面：先用 {@link AjShareAccessService#validateDocumentAccess(String)} 驗證權杖，
 * 報表取驗證時確認的那一行，按它的編號和型別取內容、分派處理，請求不帶報表編碼和型別；資料集和內容只用庫裡儲存的，請求體只接受查詢引數和匯出型別。
 * 各型別公開的欄位不同，由各型別的處理類決定：
 * Excel 的詳情、預覽都帶工作簿（檢視器用範本裡的檢視設定渲染查詢條件）；
 * Word 的詳情只返回報表名稱、型別，不返回範本原文、查詢引數，預覽只返回填好資料的文件，列印返回在瀏覽器裡直接開啟的 PDF；
 * PDF（套打）的詳情同 Word，預覽只返回按渲染白名單組裝的公開快照，不返回原快照、底圖原檔案，匯出即 PDF 檔案，不支援列印
 *
 * @author 芋道原始碼
 */
@Tag(name = "匿名訪問 - AJ 報表分享")
@RestController
@RequestMapping("/report/aj/share-access")
@Validated
@PermitAll
@TenantIgnore
public class AjShareAccessController {

    @Resource
    private AjShareAccessService shareAccessService;
    @Resource
    private AjDocumentService documentService;
    @Resource
    private AjPrintService printService;

    @GetMapping("/get")
    @Operation(summary = "獲得 AJ 分享基本資訊", description = "只返回報表型別、報表名稱、是否需要分享碼")
    @Parameter(name = "code", description = "分享編碼", required = true)
    public CommonResult<AjShareInfoRespVO> getShareInfo(@RequestParam("code") String code) {
        // 1. 按分享編碼定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByShareCode(code);
        // 2. 切換到該租戶，獲得分享基本資訊
        AjShareInfoRespVO info = TenantUtils.execute(tenantId, () -> shareAccessService.getShareInfo(code));
        return success(info);
    }

    @PostMapping("/verify")
    @Operation(summary = "驗證 AJ 分享碼，換取訪問權杖", description = "輸錯次數過多會被鎖定")
    public CommonResult<AjShareVerifyRespVO> verify(@Valid @RequestBody AjShareVerifyReqVO reqVO) {
        // 1. 按分享編碼定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByShareCode(reqVO.getCode());
        // 2. 切換到該租戶，驗證分享碼並簽發訪問權杖
        AjShareVerifyRespVO token = TenantUtils.execute(tenantId, () -> shareAccessService.verify(reqVO));
        return success(token);
    }

    @GetMapping("/dashboard")
    @Operation(summary = "匿名獲得 AJ 大屏詳情", description = "形狀同管理端的大屏詳情")
    public CommonResult<AjDashboardDesignRespVO> getDashboard(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken) {
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後獲得大屏詳情
        AjDashboardDesignRespVO dashboard = TenantUtils.execute(tenantId, () -> shareAccessService.getDashboard(accessToken));
        return success(dashboard);
    }

    @PostMapping("/dashboard-data")
    @Operation(summary = "匿名取得 AJ 大屏單個圖層的資料", description = "資料集必須是該大屏已儲存元件引用的資料集")
    public CommonResult<List<Map<String, Object>>> getDashboardData(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken,
            @RequestBody AjDashboardGetDataReqVO reqVO) {
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後取數
        List<Map<String, Object>> data = TenantUtils.execute(tenantId,
                () -> shareAccessService.getDashboardData(accessToken, reqVO));
        return success(data);
    }

    @PostMapping("/dashboard-data-page")
    @Operation(summary = "匿名分頁取得 AJ 大屏表格元件的資料",
            description = "只支援表格元件；資料集必須是該大屏已儲存元件引用的資料集；contextData 帶 pageNo、pageSize")
    public CommonResult<PageResult<Map<String, Object>>> getDashboardDataPage(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken,
            @RequestBody AjDashboardGetDataReqVO reqVO) {
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後分頁取數
        PageResult<Map<String, Object>> page = TenantUtils.execute(tenantId,
                () -> shareAccessService.getDashboardDataPage(accessToken, reqVO));
        return success(page);
    }

    @GetMapping("/document")
    @Operation(summary = "匿名獲得 AJ 資料報表",
            description = "Excel 報表帶工作簿範本、查詢引數、資料集編碼；Word、PDF 報表只返回報表名稱、型別，不返回範本原文、查詢引數；還沒儲存過內容時返回空")
    public CommonResult<AjShareDocumentRespVO> getDocument(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken) {
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後獲得資料報表
        AjDocumentDesignRespVO document = TenantUtils.execute(tenantId, () -> {
            AjReportDO report = shareAccessService.validateDocumentAccess(accessToken);
            return documentService.getDocumentForShare(report.getId(), report.getType());
        });
        return success(toShareRespVO(document));
    }

    @PostMapping("/document-preview")
    @Operation(summary = "匿名預覽 AJ 資料報表",
            description = "資料集與內容以庫裡儲存的為準，請求體只接受查詢引數。Excel 報表欄位同匿名詳情；Word 報表只返回填好資料的文件；"
                    + "PDF 報表只返回按渲染白名單組裝的公開快照，由瀏覽器生成 PDF；範本表達不了公開快照時報錯")
    public CommonResult<AjShareDocumentRespVO> previewDocument(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken,
            @Valid @RequestBody(required = false) AjShareDocumentReqVO reqVO) {
        String setParam = reqVO == null ? null : reqVO.getSetParam();
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後預覽
        AjDocumentDesignRespVO preview = TenantUtils.execute(tenantId, () -> {
            AjReportDO report = shareAccessService.validateDocumentAccess(accessToken);
            return documentService.previewDocumentForShare(report.getId(), report.getType(), setParam);
        });
        return success(toShareRespVO(preview));
    }

    @PostMapping("/document-export")
    @Operation(summary = "匿名匯出 AJ 資料報表",
            description = "返回檔案流，內容同匿名預覽。Excel 報表按 exportType 匯出 xlsx、PDF、Word（docx）；Word 報表匯出 docx，PDF 報表匯出 PDF")
    public void exportDocument(@RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken,
                               @Valid @RequestBody(required = false) AjShareDocumentReqVO reqVO, HttpServletResponse response) throws IOException {
        String setParam = reqVO == null ? null : reqVO.getSetParam();
        String exportType = reqVO == null ? null : reqVO.getExportType();
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後匯出
        AjDocumentExportBO file = TenantUtils.execute(tenantId, () -> {
            AjReportDO report = shareAccessService.validateDocumentAccess(accessToken);
            return documentService.exportDocumentForShare(report.getId(), report.getType(), setParam, exportType);
        });
        // 3. 寫出檔案
        ServletUtils.writeAttachment(response, file.getFileName(), file.getContentType(), file.getContent());
    }

    @PostMapping("/document-print")
    @Operation(summary = "匿名列印 AJ 資料報表", description = "返回 PDF 檔案流（inline），內容同匿名預覽；驗證、取數同匿名匯出。目前只有 Word 報表支援")
    public void printDocument(@RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken,
                              @Valid @RequestBody(required = false) AjShareDocumentReqVO reqVO, HttpServletResponse response) throws IOException {
        String setParam = reqVO == null ? null : reqVO.getSetParam();
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後排版 PDF
        AjDocumentExportBO file = TenantUtils.execute(tenantId, () -> {
            AjReportDO report = shareAccessService.validateDocumentAccess(accessToken);
            return documentService.printDocumentForShare(report.getId(), report.getType(), setParam);
        });
        // 3. 寫出檔案：瀏覽器直接開啟，放進 iframe 列印
        ServletUtils.writeInline(response, file.getFileName(), file.getContentType(), file.getContent());
    }

    @GetMapping("/print")
    @Operation(summary = "匿名獲得 AJ 列印範本", description = "只讀預覽用：返回範本名稱和儲存的版式；不接收業務資料，不能編輯")
    public CommonResult<AjSharePrintRespVO> getPrint(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken) {
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後獲得列印範本
        AjSharePrintRespVO print = TenantUtils.execute(tenantId, () -> {
            AjPrintRespVO template = printService.getPrintForShare(validatePrintAccess(accessToken));
            if (template == null) {
                return null;
            }
            return new AjSharePrintRespVO().setReportName(template.getName())
                    .setReportType(AjReportTypeEnum.PRINT.getType()).setContent(template.getContent())
                    .setDataSetBound(StrUtil.isNotBlank(template.getSetCode()));
        });
        return success(print);
    }

    @PostMapping("/print-data")
    @Operation(summary = "匿名按列印範本關聯的資料集取數", description = "資料集只取庫裡儲存的關聯，查詢引數只取該資料集宣告過的；沒有關聯資料集時返回空列表")
    public CommonResult<List<JSONObject>> getPrintData(
            @RequestHeader(value = SHARE_TOKEN_HEADER_PLACEHOLDER, required = false) String accessToken,
            @Valid @RequestBody(required = false) AjSharePrintReqVO reqVO) {
        String setParam = reqVO == null ? null : reqVO.getSetParam();
        // 1. 按訪問權杖定位分享所屬的租戶
        Long tenantId = shareAccessService.getTenantIdByAccessToken(accessToken);
        // 2. 切換到該租戶，完整驗證權杖後取數
        return success(TenantUtils.execute(tenantId,
                () -> printService.getPrintDataForShare(validatePrintAccess(accessToken), setParam)));
    }

    /**
     * 轉成匿名響應：只帶可以公開的欄位。PDF 報表只取報表名稱、型別和公開快照（服務層已按渲染白名單組裝），逐個欄位賦值，
     * 不按同名欄位複製：下游物件即使帶了查詢引數、資料集編碼也不會傳出去；其餘按共用響應的欄位複製
     */
    private static AjShareDocumentRespVO toShareRespVO(AjDocumentDesignRespVO document) {
        if (document != null && AjReportTypeEnum.PDF.getType().equals(document.getReportType())) {
            return new AjShareDocumentRespVO().setReportName(document.getReportName())
                    .setReportType(document.getReportType()).setContent(document.getContent());
        }
        return BeanUtils.toBean(document, AjShareDocumentRespVO.class);
    }

    /**
     * 驗證訪問權杖對應的是一個有效的列印範本分享
     *
     * @return 驗證時確認的報表編號：下游按它取內容，不使用請求裡的任何編碼，也不按分享記錄裡的編碼再查
     */
    private Long validatePrintAccess(String accessToken) {
        return shareAccessService.validateAccess(accessToken, AjReportTypeEnum.PRINT.getType()).getId();
    }

}
