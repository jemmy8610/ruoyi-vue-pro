package cn.iocoder.yudao.module.report.service.ajreport.document;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentPreviewReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import cn.iocoder.yudao.module.report.service.ajreport.document.handler.AjDocumentHandler;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.LogRecordConstants.*;

/**
 * AJ 資料報表（Excel、Word、PDF）Service 實現類
 *
 * 三種格式對外只有這一個入口，公共部分在本類：
 * 1. 基本資訊的增刪改查交給 AjReportService，型別限定為 Excel、Word、PDF
 * 2. 登入入口按編碼找到報表後，先用後設資料驗證是資料報表、狀態、可見範圍，再按這一行的編號和型別取內容；
 *    沒有設計許可權的人只取登記過的資料集、只接受資料集宣告的引數
 * 3. 儲存核對請求裡的報表編號（報表刪除後同編碼重建時，舊設計器被拒絕），再按版本號條件更新；與修改基本資訊共用一個版本號
 * 4. 匿名分享由呼叫方驗證權杖，按驗證時確認的報表編號和型別取內容，不按編碼再查：報表在驗證之後被刪除（哪怕同編碼已重建）
 *    按連結失效處理；資料集只取登記過的，取數按匿名，返回的內容只含可以公開的部分
 * 型別相關的驗證、展開、填數、匯入匯出在各型別的 {@link AjDocumentHandler} 裡：有報表的入口按庫裡報表的型別找處理類，
 * 呼叫方不指定型別；只有匯入（純檔案轉換，沒有目標報表）按傳入的型別找
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class AjDocumentServiceImpl implements AjDocumentService {

    @Resource
    private AjReportService reportService;

    /**
     * 各型別的處理類：Excel、Word、PDF 各一個
     */
    @Resource
    private List<AjDocumentHandler> handlers;

    // ========== 基本資訊 ==========

    @Override
    public Long createDocument(AjReportSaveReqVO createReqVO) {
        return reportService.createReport(createReqVO, AjReportTypeEnum.DOCUMENT_TYPES);
    }

    @Override
    public void updateDocument(AjReportSaveReqVO updateReqVO) {
        reportService.updateReport(updateReqVO, AjReportTypeEnum.DOCUMENT_TYPES);
    }

    @Override
    public void deleteDocument(Long id) {
        reportService.deleteReport(id, AjReportTypeEnum.DOCUMENT_TYPES);
    }

    @Override
    public void deleteDocumentList(List<Long> ids) {
        reportService.deleteReportList(ids, AjReportTypeEnum.DOCUMENT_TYPES);
    }

    @Override
    public Long copyDocument(AjReportCopyReqVO copyReqVO) {
        return reportService.copyReport(copyReqVO, AjReportTypeEnum.DOCUMENT_TYPES);
    }

    @Override
    public AjReportRespVO getDocument(Long id) {
        // 1. 只在資料報表裡找：不存在、是大屏或列印範本時返回 null
        AjReportDO report = reportService.getReport(id, AjReportTypeEnum.DOCUMENT_TYPES);
        if (report == null) {
            return null;
        }
        // 2. 驗證目前使用者在可見範圍內
        reportService.validateReportReadable(report);

        // 3. 返回基本資訊、可見範圍
        return BeanUtils.toBean(report, AjReportRespVO.class);
    }

    @Override
    public PageResult<AjReportRespVO> getDocumentPage(AjReportPageReqVO pageReqVO) {
        return BeanUtils.toBean(reportService.getReportPage(pageReqVO, AjReportTypeEnum.DOCUMENT_TYPES), AjReportRespVO.class);
    }

    // ========== 設計、預覽、匯入、匯出、列印 ==========

    @Override
    public AjDocumentDesignRespVO getDocumentDesign(String reportCode) {
        // 1. 報表不存在、不是資料報表時返回 null；存在時驗證狀態、可見範圍，再按編號和型別取內容
        AjReportDO meta = reportService.getReportByCode(reportCode);
        if (meta == null || !AjReportTypeEnum.DOCUMENT_TYPES.contains(meta.getType())) {
            return null;
        }
        reportService.validateReportViewable(meta);
        AjReportDO report = reportService.getReportWithContent(meta.getId(), meta.getType());
        if (report == null) {
            return null;
        }

        // 2. 始終帶報表編號、型別和版本號，設計器儲存時帶回報表編號和版本號；還沒儲存過內容時內容、資料集為空
        return BeanUtils.toBean(report, AjDocumentDesignRespVO.class, respVO -> respVO.setReportId(report.getId())
                .setReportCode(report.getCode()).setReportName(report.getName()).setReportType(report.getType()));
    }

    @Override
    @LogRecord(type = AJ_DOCUMENT_TYPE, subType = AJ_DOCUMENT_DESIGN_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_DOCUMENT_DESIGN_SUCCESS)
    public Integer designDocument(AjDocumentDesignReqVO reqVO) {
        // 1. 驗證報表存在、是資料報表、編號與設計器開啟時的一致、目前使用者在可見範圍內
        AjReportDO meta = getDocumentMeta(reqVO.getReportCode());
        if (ObjUtil.notEqual(meta.getId(), reqVO.getReportId())) { // 開啟設計器後，報表被刪除並同編碼重建：舊頁面帶的是舊報表的編號；沒帶編號的同樣拒絕
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        reportService.validateReportReadable(meta);
        // 2. 按庫裡報表的型別驗證內容、查詢引數，不看呼叫方是哪個設計器。驗證強度同各型別原有的：Excel 認工作簿快照的格式標記，
        //    Word、PDF 只要求是嚴格 JSON 物件；頁面另按設計詳情返回的型別判斷是不是本設計器的報表
        getHandler(meta.getType()).validateDesign(reqVO);

        // 3. 按版本號條件更新：版本號不一致時報衝突；成功時返回加一後的版本號，設計器下次儲存帶回
        Integer newVersion = reportService.updateReportContent(meta.getId(), meta.getType(), reqVO.getVersion(),
                new AjReportDO().setContent(reqVO.getContent()).setSetCodes(reqVO.getSetCodes()).setSetParam(reqVO.getSetParam()));

        // 4. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", meta);
        return newVersion;
    }

    @Override
    public AjDocumentDesignRespVO previewDocument(AjDocumentPreviewReqVO reqVO) {
        // 1. 驗證報表存在、是資料報表；沒有設計許可權的只能看開啟的報表；目前使用者在可見範圍內
        AjReportDO meta = getDocumentMeta(reqVO.getReportCode());
        boolean design = reportService.validateReportViewable(meta);

        // 2. 按庫裡報表的型別填數：沒有設計許可權的只取登記過的資料集、只接受資料集宣告的引數
        return getHandler(meta.getType()).preview(getDocumentContent(meta), reqVO.getSetParam(), !design, false);
    }

    @Override
    public AjDocumentImportRespVO importDocument(String type, byte[] content, String fileName) {
        return getHandler(type).importFile(content, fileName);
    }

    @Override
    @LogRecord(type = AJ_DOCUMENT_TYPE, subType = AJ_DOCUMENT_EXPORT_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_DOCUMENT_EXPORT_SUCCESS)
    public AjDocumentExportBO exportDocument(AjDocumentPreviewReqVO reqVO) {
        // 1. 驗證報表存在、是資料報表；沒有設計許可權的只能看開啟的報表；目前使用者在可見範圍內
        AjReportDO meta = getDocumentMeta(reqVO.getReportCode());
        boolean design = reportService.validateReportViewable(meta);

        // 2. 按庫裡報表的型別填數、生成檔案：取數限制同預覽
        AjDocumentExportBO file = getHandler(meta.getType()).export(getDocumentContent(meta), reqVO.getSetParam(),
                reqVO.getExportType(), !design, false);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", meta);
        LogRecordContext.putVariable("fileName", file.getFileName());
        return file;
    }

    @Override
    @LogRecord(type = AJ_DOCUMENT_TYPE, subType = AJ_DOCUMENT_PRINT_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_DOCUMENT_PRINT_SUCCESS)
    public AjDocumentExportBO printDocument(AjDocumentPreviewReqVO reqVO) {
        // 1. 驗證報表存在、是資料報表；沒有設計許可權的只能看開啟的報表；目前使用者在可見範圍內
        AjReportDO meta = getDocumentMeta(reqVO.getReportCode());
        boolean design = reportService.validateReportViewable(meta);

        // 2. 按庫裡報表的型別填數、排版成 PDF：取數限制同預覽；不支援列印的型別由處理類報錯
        AjDocumentExportBO file = getHandler(meta.getType()).print(getDocumentContent(meta), reqVO.getSetParam(), !design, false);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", meta);
        return file;
    }

    // ========== 匿名分享 ==========

    @Override
    public AjDocumentDesignRespVO getDocumentForShare(Long reportId, String type) {
        AjReportDO report = reportService.getReportWithContent(reportId, type);
        return report == null || report.getContent() == null ? null : getHandler(type).getShareDetail(report);
    }

    @Override
    public AjDocumentDesignRespVO previewDocumentForShare(Long reportId, String type, String setParam) {
        return getHandler(type).preview(getShareContent(reportId, type), setParam, true, true);
    }

    @Override
    public AjDocumentExportBO exportDocumentForShare(Long reportId, String type, String setParam, String exportType) {
        return getHandler(type).export(getShareContent(reportId, type), setParam, exportType, true, true);
    }

    @Override
    public AjDocumentExportBO printDocumentForShare(Long reportId, String type, String setParam) {
        return getHandler(type).print(getShareContent(reportId, type), setParam, true, true);
    }

    // ========== 公共：載入、驗證、分派 ==========

    /**
     * 按編碼取報表的後設資料，並驗證存在、是資料報表。只讀後設資料：大屏、列印範本的編碼按不存在處理，不會去讀它們的內容
     */
    private AjReportDO getDocumentMeta(String reportCode) {
        AjReportDO meta = reportService.getReportByCode(reportCode);
        if (meta == null || !AjReportTypeEnum.DOCUMENT_TYPES.contains(meta.getType())) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        return meta;
    }

    /**
     * 按已驗證的那一行的編號和型別取內容：驗證之後報表被刪除（哪怕同編碼已重建）就取不到，按報表不存在處理
     */
    private AjReportDO getDocumentContent(AjReportDO meta) {
        AjReportDO report = reportService.getReportWithContent(meta.getId(), meta.getType());
        if (report == null) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        return report;
    }

    /**
     * 匿名分享按編號和型別取內容：報表已不存在時按連結失效處理
     */
    private AjReportDO getShareContent(Long reportId, String type) {
        AjReportDO report = reportService.getReportWithContent(reportId, type);
        if (report == null) {
            throw exception(AJ_SHARE_LINK_INVALID);
        }
        return report;
    }

    /**
     * 按報表型別找處理類：有報表的入口傳的是庫裡報表的型別；匯入傳的是請求的型別，不是 Excel、Word、PDF 時報錯
     */
    private AjDocumentHandler getHandler(String type) {
        AjDocumentHandler handler = CollUtil.findOne(handlers, item -> item.getType().equals(type));
        if (handler == null) {
            throw exception(AJ_REPORT_TYPE_NOT_SUPPORTED, type);
        }
        return handler;
    }

}
