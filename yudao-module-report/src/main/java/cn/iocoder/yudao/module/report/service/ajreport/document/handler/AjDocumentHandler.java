package cn.iocoder.yudao.module.report.service.ajreport.document.handler;

import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DOCUMENT_PRINT_UNSUPPORTED;

/**
 * AJ 資料報表的處理類介面：一種報表型別（Excel、Word、PDF）一個實現，只做該型別自己的內容驗證、取數填數、匯入匯出。
 * 只被 AjDocumentService 呼叫：報表的載入、型別與訪問許可權驗證、儲存時的編號與版本號核對都在那裡，
 * 它按庫裡報表的型別找到對應的處理類
 *
 * 取數的兩個引數，各實現的含義相同：
 * restricted 受限訪問：沒有設計許可權的登入使用者、匿名分享為是。只取 set_codes 登記過的資料集，取數只接受資料集宣告的引數
 * share 匿名分享：按匿名取數，不採用呼叫方執行緒裡的登入身份；返回、輸出的內容只含可以公開的部分
 *
 * @author 芋道原始碼
 */
public interface AjDocumentHandler {

    /**
     * 處理的報表型別，見 AjReportTypeEnum
     */
    String getType();

    /**
     * 驗證要儲存的設計：內容非空、不超長、格式正確，查詢引數是 JSON 物件；查詢引數的長度由請求 VO 驗證，這裡不重複
     */
    void validateDesign(AjDocumentDesignReqVO reqVO);

    /**
     * 預覽：把資料集資料填進庫裡儲存的內容
     *
     * @param report   報表，含內容；呼叫方已驗證存在、型別、訪問許可權
     * @param setParam 請求的查詢引數，可為空
     */
    AjDocumentDesignRespVO preview(AjReportDO report, String setParam, boolean restricted, boolean share);

    /**
     * 匯出檔案：內容同預覽
     *
     * @param exportType 匯出的檔案格式，見 AjExcelExportTypeEnum；只匯出本格式的型別可不傳
     */
    AjDocumentExportBO export(AjReportDO report, String setParam, String exportType, boolean restricted, boolean share);

    /**
     * 列印：返回瀏覽器裡直接開啟的 PDF。預設不支援
     */
    default AjDocumentExportBO print(AjReportDO report, String setParam, boolean restricted, boolean share) {
        throw exception(AJ_DOCUMENT_PRINT_UNSUPPORTED);
    }

    /**
     * 匯入檔案：轉成本型別的快照返回；只做轉換，不寫庫、不指定目標報表
     *
     * @param fileName 檔名，可為空
     */
    AjDocumentImportRespVO importFile(byte[] content, String fileName);

    /**
     * 匿名分享的詳情：預設只有報表名稱、型別，不給範本原文、查詢引數、資料集編碼
     *
     * @param report 報表，含內容
     */
    default AjDocumentDesignRespVO getShareDetail(AjReportDO report) {
        return new AjDocumentDesignRespVO().setReportName(report.getName()).setReportType(report.getType());
    }

}
