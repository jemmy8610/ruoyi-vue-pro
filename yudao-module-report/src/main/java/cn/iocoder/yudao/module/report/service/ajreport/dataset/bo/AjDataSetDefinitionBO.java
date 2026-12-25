package cn.iocoder.yudao.module.report.service.ajreport.dataset.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * AJ 資料集定義：大屏 ZIP 裡 dataset.json 的一個元素，匯出、匯入、匯入前的指令碼許可權預檢共用
 *
 * 欄位同新表（資料集、引數、轉換）；可移植，不含編號、版本號、審計欄位和資料來源的連線配置。
 * 檔案交換結構：多餘的欄位忽略，空值不寫（不依賴 ObjectMapper 的全域性配置）
 *
 * @author 芋道原始碼
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class AjDataSetDefinitionBO {

    /**
     * 資料集編碼
     */
    private String code;
    /**
     * 資料集名稱
     */
    private String name;
    /**
     * 資料集描述
     */
    private String description;
    /**
     * 資料集型別：sql、http
     */
    private String type;
    /**
     * 資料來源編碼
     */
    private String sourceCode;
    /**
     * 查詢語句：SQL，或 HTTP 資料集的請求資訊 JSON
     */
    private String query;
    /**
     * 結果樣例
     */
    private String sampleResult;
    /**
     * 狀態：0 開啟、1 關閉；匯入時預設為開啟
     */
    private Integer status;
    /**
     * 結果快取時長，單位：秒；預設按 0（不快取）
     */
    private Integer cacheTime;
    /**
     * 查詢引數；預設按空列表處理，元素不能為 null
     */
    private List<Param> dataSetParams;
    /**
     * 資料轉換；預設按空列表處理，元素不能為 null
     */
    private List<Transform> dataSetTransforms;

    /**
     * 查詢引數
     */
    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Param {

        /**
         * 引數名
         */
        private String name;
        /**
         * 引數描述
         */
        private String description;
        /**
         * 引數型別
         */
        private String type;
        /**
         * 示例值
         */
        private String sampleValue;
        /**
         * 是否必填；匯入時預設為必填
         */
        private Boolean required;
        /**
         * JS 驗證指令碼
         */
        private String validationScript;
        /**
         * 排序；匯入時按它升序排列後從 1 重新編號
         */
        private Integer sort;

    }

    /**
     * 資料轉換
     */
    @Data
    @Accessors(chain = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Transform {

        /**
         * 轉換型別：js、javaBean、dict
         */
        private String type;
        /**
         * 轉換指令碼或字典配置
         */
        private String transformScript;
        /**
         * 執行階段：before、after；AJ 原版的定義沒有這個鍵，匯入時按後置
         */
        private String stage;
        /**
         * 排序；匯入時按它升序排列後從 1 重新編號
         */
        private Integer sort;

    }

}
