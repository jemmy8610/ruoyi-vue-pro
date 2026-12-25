package cn.iocoder.yudao.module.report.service.ajreport.share;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareInfoRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access.AjShareVerifyRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;

import java.util.List;
import java.util.Map;

/**
 * AJ 報表分享 Service 介面（匿名訪問端）
 *
 * 匿名請求沒有可信的租戶：呼叫方（Controller）先用 {@link #getTenantIdByShareCode(String)} 或 {@link #getTenantIdByAccessToken(String)}
 * 按庫裡的分享記錄定位租戶，再切換到該租戶呼叫其它方法；這裡每次請求都重新查庫驗證
 *
 * @author 芋道原始碼
 */
public interface AjShareAccessService {

    /**
     * 獲得分享的基本資訊：報表型別、名稱、是否需要分享碼
     *
     * 分享不存在、禁用、過期，或其報表不存在、禁用，統一拋「連結已失效」
     *
     * @param code 分享編碼
     * @return 分享基本資訊，不含分享碼和權杖
     */
    AjShareInfoRespVO getShareInfo(String code);

    /**
     * 驗證分享碼並簽發訪問權杖
     *
     * 輸錯計數放 Redis，達到上限後鎖定，鎖定期間即使分享碼正確也拒絕；成功後清零。沒有設分享碼的分享不需要分享碼
     *
     * @param reqVO 分享編碼、分享碼
     * @return 訪問權杖及其有效期
     */
    AjShareVerifyRespVO verify(AjShareVerifyReqVO reqVO);

    /**
     * 驗證訪問權杖，並重新查庫驗證分享和報表，供匿名訪問介面呼叫
     *
     * 驗證項：權杖簽名與有效期；分享存在（未邏輯刪除）、未過期、種子摘要一致；報表存在、啟用、編號與權杖一致、型別與期望一致。
     * 任何一項不滿足，統一拋「連結已失效」，不區分原因
     *
     * 下游讀取內容、取數都按返回的這一行的編號進行，不再按編碼查：權杖驗證透過之後報表被刪除、
     * 同編碼重建，已經開始的請求也讀不到新報表
     *
     * @param accessToken        訪問權杖（請求頭 Aj-Share-Token）
     * @param expectedReportType 期望的報表型別，見 AjReportTypeEnum
     * @return 報表的後設資料（不含設計內容）
     */
    AjReportDO validateAccess(String accessToken, String expectedReportType);

    /**
     * 驗證訪問權杖對應一個有效的資料報表（Excel、Word、PDF）分享，驗證項同 {@link #validateAccess(String, String)}
     *
     * 資料報表的匿名介面不區分 Excel、Word、PDF：下游按返回的這一行的編號和型別取內容、分派處理
     *
     * @param accessToken 訪問權杖
     * @return 報表的後設資料（不含設計內容）
     */
    AjReportDO validateDocumentAccess(String accessToken);

    /**
     * 匿名訪問大屏：形狀同管理端的大屏詳情
     *
     * @param accessToken 訪問權杖
     * @return 大屏詳情
     */
    AjDashboardDesignRespVO getDashboard(String accessToken);

    /**
     * 匿名訪問大屏取數：資料集編碼必須在該報表已儲存元件引用的資料集裡，否則拒絕
     *
     * @param accessToken 訪問權杖
     * @param reqVO       取數請求
     * @return 資料行：列名 -> 值
     */
    List<Map<String, Object>> getDashboardData(String accessToken, AjDashboardGetDataReqVO reqVO);

    /**
     * 匿名訪問大屏表格元件分頁取數（上游跟進 UP-F23）：權杖、資料集範圍的驗證同 {@link #getDashboardData}
     *
     * @param accessToken 訪問權杖
     * @param reqVO       取數請求，contextData 帶 pageNo、pageSize
     * @return 當頁資料行和總數
     */
    PageResult<Map<String, Object>> getDashboardDataPage(String accessToken, AjDashboardGetDataReqVO reqVO);

    // ========== 多租戶 ==========

    /**
     * 按分享編碼獲得分享所屬的租戶編號，並驗證租戶可用（未禁用、未過期）
     *
     * 只用這一次查詢忽略租戶，不採用請求頭裡的租戶編號；分享不存在、已刪除，或租戶不可用，統一拋「連結已失效」
     *
     * @param shareCode 分享編碼
     * @return 租戶編號
     */
    // DONE @AI：getTenantIdByShareCode？還是 Code 這樣更統一點；已統一為 getTenantIdByShareCode(String shareCode)
    Long getTenantIdByShareCode(String shareCode);

    /**
     * 按訪問權杖獲得分享所屬的租戶編號，同 {@link #getTenantIdByShareCode(String)}
     *
     * 這裡只驗證權杖的簽名和有效期，切換租戶後仍須呼叫 {@link #validateAccess(String, String)} 完整驗證
     *
     * @param accessToken 訪問權杖
     * @return 租戶編號
     */
    // DONE @AI：getTenantIdByAccessToken
    Long getTenantIdByAccessToken(String accessToken);

}
