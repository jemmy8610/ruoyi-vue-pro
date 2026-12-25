package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - AJ 資料集 Response VO")
@Data
public class AjDataSetRespVO {

    @Schema(description = "編號", example = "1024")
    private Long id;

    @Schema(description = "資料集編碼", example = "order_list")
    private String code;

    @Schema(description = "資料集名稱", example = "訂單列表")
    private String name;

    @Schema(description = "資料集描述")
    private String description;

    @Schema(description = "資料集型別，參見 AjDataSetTypeEnum 列舉", example = "sql")
    private String type;

    @Schema(description = "資料來源編碼")
    private String sourceCode;

    @Schema(description = "查詢內容：sql 型別為查詢 SQL，http 型別為請求資訊 JSON")
    private String query;

    @Schema(description = "結果樣例 JSON")
    private String sampleResult;

    @Schema(description = "狀態，參見 CommonStatusEnum 列舉", example = "0")
    private Integer status;

    @Schema(description = "建立時間")
    private LocalDateTime createTime;

    @Schema(description = "更新時間")
    private LocalDateTime updateTime;

    @Schema(description = "結果快取時長，單位：秒；0 表示不快取", example = "60")
    private Integer cacheTime;

    @Schema(description = "版本號，修改時帶回")
    private Integer version;

    @Schema(description = "查詢引數列表，僅詳情返回")
    private List<AjDataSetSaveReqVO.Param> params;

    @Schema(description = "資料轉換列表，僅詳情返回")
    private List<AjDataSetSaveReqVO.Transform> transforms;

}
