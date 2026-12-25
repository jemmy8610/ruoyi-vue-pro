package cn.iocoder.yudao.module.report.enums;

/**
 * 報表模組的操作日誌常量
 *
 * 注意：操作日誌內容不要出現資料來源的連線配置（含口令、請求頭）
 *
 * @author 芋道原始碼
 */
public interface LogRecordConstants {

    // ======================= AJ_DATA_SOURCE 資料來源 =======================

    String AJ_DATA_SOURCE_TYPE = "AJ 資料來源";
    String AJ_DATA_SOURCE_CREATE_SUB_TYPE = "建立資料來源";
    String AJ_DATA_SOURCE_CREATE_SUCCESS = "建立了資料來源【{{#dataSource.name}}】（{{#dataSource.code}}）";
    String AJ_DATA_SOURCE_UPDATE_SUB_TYPE = "更新資料來源";
    String AJ_DATA_SOURCE_UPDATE_SUCCESS = "更新了資料來源【{{#dataSource.name}}】（{{#dataSource.code}}）";
    String AJ_DATA_SOURCE_DELETE_SUB_TYPE = "刪除資料來源";
    String AJ_DATA_SOURCE_DELETE_SUCCESS = "刪除了資料來源【{{#dataSource.name}}】（{{#dataSource.code}}）";

    // ======================= AJ_DATA_SET 資料集 =======================

    String AJ_DATA_SET_TYPE = "AJ 資料集";
    String AJ_DATA_SET_CREATE_SUB_TYPE = "建立資料集";
    String AJ_DATA_SET_CREATE_SUCCESS = "建立了資料集【{{#dataSet.name}}】（{{#dataSet.code}}）";
    String AJ_DATA_SET_UPDATE_SUB_TYPE = "更新資料集";
    String AJ_DATA_SET_UPDATE_SUCCESS = "更新了資料集【{{#dataSet.name}}】（{{#dataSet.code}}）";
    String AJ_DATA_SET_DELETE_SUB_TYPE = "刪除資料集";
    String AJ_DATA_SET_DELETE_SUCCESS = "刪除了資料集【{{#dataSet.name}}】（{{#dataSet.code}}）";
    String AJ_DATA_SET_COPY_SUB_TYPE = "複製資料集";
    String AJ_DATA_SET_COPY_SUCCESS = "複製資料集【{{#sourceDataSet.name}}】（{{#sourceDataSet.code}}）為【{{#dataSet.name}}】（{{#dataSet.code}}）";

    // ======================= AJ_REPORT 報表目錄 =======================

    String AJ_REPORT_TYPE = "AJ 報表";
    String AJ_REPORT_CREATE_SUB_TYPE = "建立報表";
    String AJ_REPORT_CREATE_SUCCESS = "建立了報表【{{#report.name}}】（{{#report.code}}）";
    String AJ_REPORT_UPDATE_SUB_TYPE = "更新報表";
    String AJ_REPORT_UPDATE_SUCCESS = "更新了報表【{{#report.name}}】（{{#report.code}}）";
    String AJ_REPORT_DELETE_SUB_TYPE = "刪除報表";
    String AJ_REPORT_DELETE_SUCCESS = "刪除了報表【{{#report.name}}】（{{#report.code}}）";
    String AJ_REPORT_COPY_SUB_TYPE = "複製報表";
    String AJ_REPORT_COPY_SUCCESS = "複製了報表（{{#sourceReportCode}}）為【{{#report.name}}】（{{#report.code}}）";

    // ======================= AJ_DASHBOARD 大屏 =======================

    String AJ_DASHBOARD_TYPE = "AJ 大屏";
    String AJ_DASHBOARD_SAVE_SUB_TYPE = "儲存大屏設計";
    String AJ_DASHBOARD_SAVE_SUCCESS = "儲存了大屏（{{#reqVO.reportCode}}）的設計";
    String AJ_DASHBOARD_EXPORT_SUB_TYPE = "匯出大屏";
    String AJ_DASHBOARD_EXPORT_SUCCESS = "匯出了大屏（{{#reportCode}}）";
    String AJ_DASHBOARD_IMPORT_SUB_TYPE = "匯入大屏";
    String AJ_DASHBOARD_IMPORT_SUCCESS = "匯入了大屏（{{#reportCode}}）";

    // ======================= AJ_DOCUMENT 資料報表（Excel、Word、PDF） =======================

    String AJ_DOCUMENT_TYPE = "AJ 資料報表";
    String AJ_DOCUMENT_DESIGN_SUB_TYPE = "儲存資料報表設計";
    String AJ_DOCUMENT_DESIGN_SUCCESS = "儲存了資料報表【{{#report.name}}】（{{#report.code}}）的設計";
    String AJ_DOCUMENT_EXPORT_SUB_TYPE = "匯出資料報表";
    String AJ_DOCUMENT_EXPORT_SUCCESS = "匯出了資料報表【{{#report.name}}】（{{#report.code}}），檔案 {{#fileName}}";
    String AJ_DOCUMENT_PRINT_SUB_TYPE = "列印資料報表";
    String AJ_DOCUMENT_PRINT_SUCCESS = "列印了資料報表【{{#report.name}}】（{{#report.code}}）";

    // ======================= AJ_SHARE 分享 =======================

    String AJ_SHARE_TYPE = "AJ 報表分享";
    String AJ_SHARE_CREATE_SUB_TYPE = "建立分享";
    String AJ_SHARE_CREATE_SUCCESS = "分享了報表【{{#share.reportName}}】（{{#share.reportCode}}），分享編碼 {{#share.code}}";
    String AJ_SHARE_DELAY_SUB_TYPE = "分享延期";
    String AJ_SHARE_DELAY_SUCCESS = "延期了報表（{{#share.reportCode}}）的分享 {{#share.code}}";
    String AJ_SHARE_DELETE_SUB_TYPE = "刪除分享";
    String AJ_SHARE_DELETE_SUCCESS = "刪除了報表（{{#share.reportCode}}）的分享 {{#share.code}}";

}
