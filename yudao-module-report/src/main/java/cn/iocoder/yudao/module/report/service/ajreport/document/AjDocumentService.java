package cn.iocoder.yudao.module.report.service.ajreport.document;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.document.vo.AjDocumentPreviewReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.service.ajreport.document.bo.AjDocumentExportBO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * AJ 資料報表（Excel、Word、PDF）Service 介面
 *
 * @author 芋道原始碼
 */
public interface AjDocumentService {

    // ========== 基本資訊 ==========

    /**
     * 建立資料報表：只有基本資訊、可見範圍，設計內容在設計器裡儲存
     *
     * @param createReqVO 建立資訊，型別只能是 Excel、Word、PDF
     * @return 報表編號
     */
    Long createDocument(@Valid AjReportSaveReqVO createReqVO);

    /**
     * 修改資料報表的基本資訊、可見範圍：必須帶版本號，編碼、型別不可修改
     *
     * @param updateReqVO 更新資訊
     */
    void updateDocument(@Valid AjReportSaveReqVO updateReqVO);

    /**
     * 刪除資料報表：邏輯刪除，同時撤銷它的全部分享
     *
     * @param id 報表編號
     */
    void deleteDocument(Long id);

    /**
     * 批次刪除資料報表：逐張驗證、刪除
     *
     * @param ids 報表編號陣列
     */
    void deleteDocumentList(List<Long> ids);

    /**
     * 複製資料報表：基本資訊、可見範圍、設計內容一起復制，分享不復制
     *
     * @param copyReqVO 源報表編號，新的名稱、編碼
     * @return 新報表的編號
     */
    Long copyDocument(@Valid AjReportCopyReqVO copyReqVO);

    /**
     * 獲得資料報表的基本資訊、可見範圍，不含設計內容；驗證可見範圍
     *
     * @param id 報表編號
     * @return 報表；不存在返回 null
     */
    AjReportRespVO getDocument(Long id);

    /**
     * 獲得資料報表分頁：不按可見範圍過濾，只含列表展示的欄位
     *
     * @param pageReqVO 分頁查詢
     * @return 資料報表分頁
     */
    PageResult<AjReportRespVO> getDocumentPage(AjReportPageReqVO pageReqVO);

    // ========== 設計、預覽、匯入、匯出、列印 ==========

    /**
     * 獲得資料報表的設計內容（設計器、檢視器用）：始終帶報表編號、型別和版本號；還沒儲存過內容時內容、資料集為空
     *
     * @param reportCode 報表編碼
     * @return 設計內容；報表不存在、不是資料報表時返回 null
     */
    AjDocumentDesignRespVO getDocumentDesign(String reportCode);

    /**
     * 儲存資料報表的設計內容：核對報表編號與設計器開啟時的一致，內容按庫裡報表的型別驗證，按版本號條件更新
     *
     * @param reqVO 設計內容，帶開啟設計器時的報表編號、版本號
     * @return 儲存後的版本號，設計器下次儲存時帶回
     */
    Integer designDocument(AjDocumentDesignReqVO reqVO);

    /**
     * 預覽資料報表：用資料集填充已儲存的設計內容
     *
     * @param reqVO 報表編碼、查詢引數
     * @return 填好資料的內容；PDF 報表由瀏覽器按返回的快照生成 PDF
     */
    AjDocumentDesignRespVO previewDocument(AjDocumentPreviewReqVO reqVO);

    /**
     * 匯入檔案：只把檔案轉成指定型別的快照返回，不寫庫、不指定目標報表
     *
     * @param type     要轉成哪種報表的內容，只能是 Excel、Word、PDF，見 AjReportTypeEnum
     * @param content  檔案內容
     * @param fileName 檔名，可為空
     * @return 轉換後的快照
     */
    AjDocumentImportRespVO importDocument(String type, byte[] content, String fileName);

    /**
     * 匯出資料報表：內容同預覽。匯出的檔案格式（reqVO 的 exportType）與報表型別是兩回事：
     * Excel 報表可以匯出 xlsx、PDF、docx，Word、PDF 報表只匯出本格式
     *
     * @param reqVO 報表編碼、查詢引數、匯出格式
     * @return 匯出的檔案
     */
    AjDocumentExportBO exportDocument(AjDocumentPreviewReqVO reqVO);

    /**
     * 列印資料報表：把填好資料的內容排版成瀏覽器裡直接開啟的 PDF；目前只有 Word 報表支援
     *
     * @param reqVO 報表編碼、查詢引數
     * @return 列印用的 PDF 檔案
     */
    AjDocumentExportBO printDocument(AjDocumentPreviewReqVO reqVO);

    // ========== 匿名分享 ==========

    /**
     * 匿名分享讀取資料報表：Excel 帶工作簿範本，Word、PDF 只有報表名稱、型別
     *
     * @param reportId 報表編號，取自呼叫方驗證分享權杖時確認的那張報表
     * @param type     報表型別，見 AjReportTypeEnum
     * @return 報表已不存在、還沒儲存過內容時返回 null
     */
    AjDocumentDesignRespVO getDocumentForShare(Long reportId, String type);

    /**
     * 匿名分享預覽資料報表：同 {@link #previewDocument(AjDocumentPreviewReqVO)}，按匿名取數
     *
     * @param reportId 報表編號，取自呼叫方驗證分享權杖時確認的那張報表
     * @param type     報表型別，見 AjReportTypeEnum
     * @param setParam 查詢引數，可為空
     * @return 填好資料的內容
     */
    AjDocumentDesignRespVO previewDocumentForShare(Long reportId, String type, String setParam);

    /**
     * 匿名分享匯出資料報表：同 {@link #exportDocument(AjDocumentPreviewReqVO)}，按匿名取數
     *
     * @param reportId   報表編號，取自呼叫方驗證分享權杖時確認的那張報表
     * @param type       報表型別，見 AjReportTypeEnum
     * @param setParam   查詢引數，可為空
     * @param exportType 匯出的檔案格式；只匯出本格式的型別可不傳
     * @return 匯出的檔案
     */
    AjDocumentExportBO exportDocumentForShare(Long reportId, String type, String setParam, String exportType);

    /**
     * 匿名分享列印資料報表：同 {@link #printDocument(AjDocumentPreviewReqVO)}，按匿名取數
     *
     * @param reportId 報表編號，取自呼叫方驗證分享權杖時確認的那張報表
     * @param type     報表型別，見 AjReportTypeEnum
     * @param setParam 查詢引數，可為空
     * @return 列印用的 PDF 檔案
     */
    AjDocumentExportBO printDocumentForShare(Long reportId, String type, String setParam);

}
