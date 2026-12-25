package cn.iocoder.yudao.module.report.service.ajreport.report;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;

/**
 * AJ 報表 Service 介面
 *
 * @author 芋道原始碼
 */
public interface AjReportService {

    /**
     * 建立報表
     *
     * @param createReqVO 建立資訊
     * @param types 允許的報表型別
     * @return 編號
     */
    Long createReport(@Valid AjReportSaveReqVO createReqVO, Collection<String> types);

    /**
     * 修改報表的基本資訊、可見範圍
     *
     * @param updateReqVO 更新資訊
     * @param types 允許的報表型別
     */
    void updateReport(@Valid AjReportSaveReqVO updateReqVO, Collection<String> types);

    /**
     * 刪除報表，並撤銷它的全部分享
     *
     * @param id 編號
     * @param types 允許的報表型別
     */
    void deleteReport(Long id, Collection<String> types);

    /**
     * 批次刪除報表
     *
     * @param ids 編號陣列
     * @param types 允許的報表型別
     */
    void deleteReportList(List<Long> ids, Collection<String> types);

    /**
     * 複製報表
     *
     * @param copyReqVO 複製資訊
     * @param types 允許的報表型別
     * @return 新報表編號
     */
    Long copyReport(@Valid AjReportCopyReqVO copyReqVO, Collection<String> types);

    /**
     * 獲得報表的後設資料（不含設計內容）
     *
     * @param id 編號
     * @param types 允許的報表型別
     * @return 報表
     */
    AjReportDO getReport(Long id, Collection<String> types);

    /**
     * 按編碼獲得報表的後設資料（不含設計內容），不限型別
     *
     * @param reportCode 報表編碼
     * @return 報表
     */
    AjReportDO getReportByCode(String reportCode);

    /**
     * 獲得報表，含設計內容
     *
     * @param id 編號
     * @param type 報表型別
     * @return 報表
     */
    AjReportDO getReportWithContent(Long id, String type);

    /**
     * 按編碼和型別獲得報表，含設計內容：一次查詢，型別不符時取不到，不會讀其它型別報表的內容
     *
     * @param reportCode 報表編碼
     * @param type 報表型別
     * @return 報表
     */
    AjReportDO getReportWithContentByCode(String reportCode, String type);

    /**
     * 獲得報表分頁
     *
     * @param pageReqVO 分頁查詢
     * @param types 允許的報表型別
     * @return 報表分頁（只含列表展示的列）
     */
    PageResult<AjReportDO> getReportPage(AjReportPageReqVO pageReqVO, Collection<String> types);

    /**
     * 儲存設計內容
     *
     * @param id 編號
     * @param type 報表型別
     * @param version 開啟設計器時拿到的版本號
     * @param updateObj 要寫入的列
     * @return 儲存後的版本號
     */
    Integer updateReportContent(Long id, String type, Integer version, AjReportDO updateObj);

    /**
     * 大屏下載次數加一
     *
     * @param reportCode 報表編碼
     */
    void increaseDownloadCount(String reportCode);

    /**
     * 驗證目前登入使用者在報表的可見範圍內
     *
     * @param report 報表
     */
    void validateReportReadable(AjReportDO report);

    /**
     * 驗證目前登入使用者可以檢視報表
     *
     * @param report 報表
     * @return 目前使用者是否有該報表所屬功能域的設計許可權
     */
    boolean validateReportViewable(AjReportDO report);

}
