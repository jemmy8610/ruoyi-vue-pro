package cn.iocoder.yudao.module.report.enums;

/**
 * 報表模組的許可權標識常量
 *
 * 只收錄業務程式碼中動態驗證的許可權標識，與選單配置的許可權標識保持一致；介面上的 {@code @PreAuthorize} 仍直接書寫許可權標識
 *
 * AJ-Report 的許可權標識統一為 report:aj:模組:動作 格式（遷移計劃 D10），與選單按鈕、前端常量、介面註解一致
 *
 * @author 芋道原始碼
 */
public interface PermissionConstants {

    /**
     * UReport2 檢視許可權：檢視報表列表，預覽、列印、匯出已儲存的報表
     *
     * 對應 [報表管理 -> UReport2 報表] 選單
     */
    String UREPORT2_QUERY = "report:ureport:query";
    /**
     * UReport2 設計許可權：新建、設計、儲存、刪除報表，配置資料來源；同時包含檢視許可權的全部功能
     *
     * 對應 [報表管理 -> UReport2 報表 -> 報表設計] 按鈕
     */
    String UREPORT2_DESIGN = "report:ureport:design";

    /**
     * AJ 資料來源修改許可權：詳情介面據此決定是否返回請求頭、請求體等連線配置（編輯需要）
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料來源 -> 修改] 按鈕
     */
    String AJ_DATA_SOURCE_UPDATE = "report:aj:data-source:update";

    /**
     * AJ 資料集查詢許可權：匯出大屏的完整包（附帶資料集定義 dataset.json）需要
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料集 -> 查詢] 按鈕
     */
    String AJ_DATA_SET_QUERY = "report:aj:data-set:query";
    /**
     * AJ 資料集新增許可權：匯入大屏時，匯入檔案帶有資料集定義需要
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料集 -> 新增] 按鈕
     */
    String AJ_DATA_SET_CREATE = "report:aj:data-set:create";
    /**
     * AJ 資料集修改許可權：沒有指令碼許可權的人修改已有資料集時，指令碼未改動的測試預覽需要
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料集 -> 修改] 按鈕
     */
    String AJ_DATA_SET_UPDATE = "report:aj:data-set:update";
    /**
     * AJ 資料集指令碼許可權：新增、修改、複製含 JS/Groovy 指令碼的資料集，測試預覽未儲存的指令碼，驗證引數；
     * 匯入大屏時，匯入的資料集定義含 JS、Groovy 指令碼也需要
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料集 -> 指令碼] 按鈕
     */
    String AJ_DATA_SET_SCRIPT = "report:aj:data-set:script";

    /**
     * AJ 大屏分享許可權：建立大屏報表的分享
     *
     * 對應 [報表管理 -> AJ 報表 -> 大屏報表 -> 分享] 按鈕
     */
    String AJ_DASHBOARD_SHARE = "report:aj:dashboard:share";
    /**
     * AJ 大屏設計許可權：儲存大屏設計；有它的人取數時不限定在大屏已登記的資料集內（設計器要預覽未儲存的元件）
     *
     * 對應 [報表管理 -> AJ 報表 -> 大屏報表 -> 設計] 按鈕
     */
    String AJ_DASHBOARD_DESIGN = "report:aj:dashboard:design";
    /**
     * AJ 資料報表（Excel、Word、PDF）分享許可權：建立資料報表的分享
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料報表 -> 分享] 按鈕
     */
    String AJ_DOCUMENT_SHARE = "report:aj:document:share";
    /**
     * AJ 資料報表（Excel、Word、PDF）設計許可權：儲存設計、檔案轉換
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料報表 -> 設計] 按鈕
     */
    String AJ_DOCUMENT_DESIGN = "report:aj:document:design";
    /**
     * AJ 資料報表（Excel、Word、PDF）檢視許可權
     *
     * 對應 [報表管理 -> AJ 報表 -> 資料報表 -> 檢視] 按鈕
     */
    String AJ_DOCUMENT_QUERY = "report:aj:document:query";
    /**
     * AJ 大屏檢視許可權
     *
     * 對應 [報表管理 -> AJ 報表 -> 大屏報表 -> 檢視] 按鈕
     */
    String AJ_DASHBOARD_QUERY = "report:aj:dashboard:query";
    /**
     * AJ 列印範本分享許可權：建立列印範本的分享
     *
     * 對應 [報表管理 -> AJ 報表 -> 列印範本 -> 分享] 按鈕
     */
    String AJ_PRINT_SHARE = "report:aj:print:share";

}
