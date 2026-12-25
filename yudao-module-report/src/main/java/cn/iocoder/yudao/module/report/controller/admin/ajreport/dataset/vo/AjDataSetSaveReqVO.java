package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.validation.InEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformStageEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * @author 芋道原始碼
 */
@Schema(description = "管理後台 - AJ 資料集新增/修改 Request VO")
@Data
public class AjDataSetSaveReqVO {

    /**
     * sample_result 是 mediumtext 列（16777215 位元組）：原 text 列放不下第一行帶長文字欄位的結果樣例，上游跟進 I426AV。
     * 按 UTF-16 字元計，每字元最多 3 位元組，寫滿約 768KB，遠在列容量內
     */
    public static final int SAMPLE_RESULT_MAX_LENGTH = 262144;
    /**
     * query 是 text 列（65535 位元組，按每字元最多 3 位元組計；原 varchar(2048) 放不下多表關聯、CTE 的報表 SQL，上游跟進 UP-07）
     */
    public static final int QUERY_MAX_LENGTH = 21845;
    /**
     * 結果快取時長的上限，單位：秒（1 天）；實際生效時長另受 yudao.report.ajreport.cache.max-ttl-seconds 限制
     */
    public static final int CACHE_TIME_MAX = 86400;

    @Schema(description = "編號，修改時必填", example = "1024")
    private Long id;

    @Schema(description = "資料集編碼，未刪除的資料集中唯一，建立後不可修改", requiredMode = Schema.RequiredMode.REQUIRED, example = "order_list")
    @NotBlank(message = "資料集編碼不能為空")
    @Size(max = 50, message = "資料集編碼長度不能超過 50")
    private String code;

    @Schema(description = "資料集名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "訂單列表")
    @NotBlank(message = "資料集名稱不能為空")
    @Size(max = 100, message = "資料集名稱長度不能超過 100")
    private String name;

    @Schema(description = "資料集描述", example = "按狀態查詢訂單")
    @Size(max = 255, message = "資料集描述長度不能超過 255")
    private String description;

    @Schema(description = "資料集型別，參見 AjDataSetTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "sql")
    @NotBlank(message = "資料集型別不能為空")
    @InEnum(value = AjDataSetTypeEnum.class, message = "資料集型別必須是 {value}")
    private String type;

    @Schema(description = "資料來源編碼；http 型別不需要", example = "mysql_ajreport")
    @Size(max = 50, message = "資料來源編碼長度不能超過 50")
    private String sourceCode;

    @Schema(description = "查詢內容：sql 型別為查詢 SQL；http 型別為請求資訊 JSON（apiUrl、method、header、body）")
    @Size(max = QUERY_MAX_LENGTH, message = "查詢內容長度不能超過 " + QUERY_MAX_LENGTH)
    private String query;

    @Schema(description = "結果樣例，JSON 陣列；儲存時只保留第一行")
    @Size(max = SAMPLE_RESULT_MAX_LENGTH, message = "結果樣例長度不能超過 " + SAMPLE_RESULT_MAX_LENGTH)
    private String sampleResult;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "狀態不能為空")
    @InEnum(value = CommonStatusEnum.class, message = "狀態必須是 {value}")
    private Integer status;

    @Schema(description = "結果快取時長，單位：秒；0 或空表示不快取", example = "60")
    @Min(value = 0, message = "結果快取時長不能小於 0")
    @Max(value = CACHE_TIME_MAX, message = "結果快取時長不能超過 " + CACHE_TIME_MAX + " 秒")
    private Integer cacheTime;

    @Schema(description = "版本號，修改時必填，取自詳情", example = "1")
    private Integer version;

    @Schema(description = "查詢引數列表；儲存時按編號比對：帶回原編號的修改，沒有編號的新增，未提交的邏輯刪除")
    @Valid
    @Size(max = 200, message = "查詢引數不能超過 200 個")
    private List<@NotNull(message = "查詢引數不能為空") Param> params;

    @Schema(description = "資料轉換列表；儲存時按編號比對，同查詢引數；順序號按提交順序從 1 起")
    @Valid
    @Size(max = 50, message = "資料轉換不能超過 50 個")
    private List<@NotNull(message = "資料轉換不能為空") Transform> transforms;

    /**
     * 查詢引數項，對應 AJ-Report 的 DataSetParamDto（欄位名對映見資料集匯入匯出）
     */
    @Schema(description = "管理後台 - AJ 資料集查詢引數")
    @Data
    public static class Param {

        @Schema(description = "編號；修改時帶回詳情裡的編號，新增的引數為空", example = "1024")
        private Long id;

        @Schema(description = "引數名，對應 SQL 裡的 ${引數名}", requiredMode = Schema.RequiredMode.REQUIRED, example = "orderNo")
        @NotBlank(message = "引數名不能為空")
        @Size(max = 50, message = "引數名長度不能超過 50")
        private String name;

        @Schema(description = "引數描述", example = "訂單號")
        @Size(max = 100, message = "引數描述長度不能超過 100")
        private String description;

        @Schema(description = "引數型別", example = "string")
        @Size(max = 255, message = "引數型別長度不能超過 255")
        private String type;

        @Schema(description = "示例值，預覽取數和設計器的預設引數值", example = "10001")
        @Size(max = 1080, message = "示例值長度不能超過 1080")
        private String sampleValue;

        @Schema(description = "是否必填；為空時按必填處理", example = "true")
        private Boolean required;

        @Schema(description = "驗證指令碼（JS），返回 true 表示透過，也可以返回轉換後的引數值；非空時需要指令碼許可權")
        @Size(max = 2048, message = "驗證指令碼長度不能超過 2048")
        private String validationScript;

        @Schema(description = "排序；儲存時按提交順序從 1 重新編號", example = "1")
        private Integer sort;

    }

    /**
     * 資料轉換項，對應 AJ-Report 的 DataSetTransformDto（欄位名對映見資料集匯入匯出）
     */
    @Schema(description = "管理後台 - AJ 資料集資料轉換")
    @Data
    public static class Transform {

        @Schema(description = "編號；修改時帶回詳情裡的編號，新增的轉換為空", example = "1024")
        private Long id;

        @Schema(description = "轉換型別，參見 AjDataSetTransformTypeEnum 列舉：js、javaBean（Groovy）、dict（字典翻譯）", requiredMode = Schema.RequiredMode.REQUIRED, example = "dict")
        @NotBlank(message = "轉換型別不能為空")
        @InEnum(value = AjDataSetTransformTypeEnum.class, message = "轉換型別必須是 {value}")
        private String type;

        @Schema(description = "轉換指令碼：js、javaBean 型別為指令碼，非空時需要指令碼許可權；dict 型別為 {欄位: {鍵: 顯示值}} 的 JSON")
        @Size(max = 10800, message = "轉換指令碼長度不能超過 10800")
        private String transformScript;

        @Schema(description = "執行階段，參見 AjDataSetTransformStageEnum 列舉：before（前置處理，只支援 js、javaBean）、after（後置轉換）；為空按後置",
                example = "after")
        @InEnum(value = AjDataSetTransformStageEnum.class, message = "執行階段必須是 {value}")
        private String stage;

        @Schema(description = "排序；儲存時按提交順序從 1 重新編號", example = "1")
        private Integer sort;

        /**
         * 空白的執行階段按未指定（null）處理，即後置；非空白的取值由 @InEnum 驗證
         */
        public Transform setStage(String stage) {
            this.stage = StrUtil.isBlank(stage) ? null : stage;
            return this;
        }

    }

}
