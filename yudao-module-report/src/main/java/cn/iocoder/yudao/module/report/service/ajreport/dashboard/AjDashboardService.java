package cn.iocoder.yudao.module.report.service.ajreport.dashboard;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * AJ 大屏 Service 介面
 *
 * @author 芋道原始碼
 */
public interface AjDashboardService {

    /**
     * 獲得大屏設計詳情
     *
     * 登入入口，驗證狀態和可見範圍。報表不存在或不是大屏時返回空物件；存在時始終帶報表編號、編碼、版本號，
     * content 原樣返回儲存的 {dashboard, widgets} JSON 串，還沒儲存過設計時為 null
     *
     * @param reportCode 報表編碼
     * @return 大屏設計詳情
     */
    AjDashboardDesignRespVO getDashboardDesign(String reportCode);

    /**
     * 匿名分享讀取大屏設計：不驗證登入使用者的可見範圍，由呼叫方驗證分享權杖
     *
     * @param reportId 報表編號，取自驗證分享權杖時確認的那張報表；不按編碼再查，避免期間同編碼重建後讀到另一張
     * @return 大屏，結構同 {@link #getDashboardDesign(String)}；報表已不存在時返回空物件
     */
    AjDashboardDesignRespVO getDashboardForShare(Long reportId);

    /**
     * 儲存大屏設計：設計器生成的 {dashboard, widgets} JSON 原樣寫入報表行，關聯的資料集從元件讀出
     *
     * 儲存前驗證報表存在且型別是大屏、編號與詳情返回的一致；帶報表版本號做樂觀鎖：必須帶回詳情裡的版本號
     *
     * @param reqVO 設計內容，含報表編號和版本號
     * @return 儲存後的版本號
     */
    Integer designDashboard(AjDashboardDesignReqVO reqVO);

    /**
     * 圖表取數，同 AJ-Report 的 getChartData：取數走資料集，並按時間粒度補全時間軸
     *
     * 不做許可權判斷，由呼叫方負責
     *
     * @param reqVO 圖表取數請求
     * @return 資料行，列由資料集決定
     */
    List<Map<String, Object>> getChartDataList(AjDashboardGetDataReqVO reqVO);

    /**
     * 匿名分享的圖表取數：同 {@link #getChartDataList(AjDashboardGetDataReqVO)}，但時間軸補全的點數有上限，超過時原樣返回資料
     *
     * 不做許可權判斷，由呼叫方負責
     *
     * @param reqVO 圖表取數請求
     * @return 資料行，列由資料集決定
     */
    List<Map<String, Object>> getChartDataListForShare(AjDashboardGetDataReqVO reqVO);

    /**
     * 表格元件分頁取數（上游跟進 UP-F23）：contextData 帶 pageNo、pageSize，由資料來源分頁並返回真實總數，不補全時間軸
     *
     * 只允許圖表型別為 widget-table；分頁引數、支援的資料來源型別見 {@link AjDataSetService#getDataSetDataPageWithTotal(String, Map)}。
     * 不做許可權判斷，由呼叫方負責
     *
     * @param reqVO 表格分頁取數請求
     * @return 當頁資料行和總數
     */
    PageResult<Map<String, Object>> getChartDataPage(AjDashboardGetDataReqVO reqVO);

    /**
     * 匿名分享的表格元件分頁取數：同 {@link #getChartDataPage(AjDashboardGetDataReqVO)}，按匿名分享執行
     * （只接受資料集宣告的引數和分頁引數，不帶後台登入身份）
     *
     * 不做許可權判斷，由呼叫方負責
     *
     * @param reqVO 表格分頁取數請求
     * @return 當頁資料行和總數
     */
    PageResult<Map<String, Object>> getChartDataPageForShare(AjDashboardGetDataReqVO reqVO);

    /**
     * 匯出大屏 ZIP，並把下載次數加一
     *
     * @param reportCode  報表編碼
     * @param showDataSet 匯出方式，列舉 {@link cn.iocoder.yudao.module.report.enums.ajreport.dashboard.AjDashboardExportTypeEnum}：
     *                    0 不含資料集（元件的 dataType 置為 staticData），1 或空含資料集（保留引用，不帶定義），
     *                    2 完整包（附帶資料集定義 dataset.json，需要資料集查詢許可權）；其他取值拒絕
     * @return ZIP 內容
     */
    byte[] exportDashboard(String reportCode, Integer showDataSet);

    /**
     * 匯入大屏 ZIP，覆蓋指定報表的設計
     *
     * @param reportCode 目標報表編碼
     * @param file       ZIP 檔案
     */
    void importDashboard(String reportCode, MultipartFile file);

}
