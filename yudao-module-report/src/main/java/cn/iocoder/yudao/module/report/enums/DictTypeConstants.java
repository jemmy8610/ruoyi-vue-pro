package cn.iocoder.yudao.module.report.enums;

import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;

/**
 * Report 字典型別的列舉類
 *
 * @author 芋道原始碼
 */
public interface DictTypeConstants {

    /**
     * AJ 資料來源型別：只提供名稱、排序、啟用狀態；取值必須是 {@link AjDataSourceTypeEnum} 的子集，執行時仍以列舉為準
     */
    String AJ_DATA_SOURCE_TYPE = "report_aj_data_source_type";
    /**
     * AJ 資料集型別：取值必須是 {@link AjDataSetTypeEnum} 的子集
     */
    String AJ_DATA_SET_TYPE = "report_aj_data_set_type";
    /**
     * AJ 資料轉換型別：取值必須是 {@link AjDataSetTransformTypeEnum} 的子集；是否指令碼仍以列舉為準
     */
    String AJ_DATA_SET_TRANSFORM_TYPE = "report_aj_data_set_transform_type";
    /**
     * AJ 報表型別：取值必須是 {@link AjReportTypeEnum} 的子集
     */
    String AJ_REPORT_TYPE = "report_aj_report_type";
    /**
     * AJ 分享有效期：取值是有效天數，0 為永久有效（同源字典 SHARE_VAILD）；只用於前端下拉和展示，服務端只驗證 0 ~ 3650
     */
    String AJ_SHARE_VALID_DAYS = "report_aj_share_valid_days";

}
