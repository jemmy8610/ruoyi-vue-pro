package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo;

import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理後台 - AJ 資料集測試預覽 Response VO")
@Data
public class AjDataSetTestRespVO {

    @Schema(description = "資料行，已經過資料轉換")
    private List<JSONObject> list;

    @Schema(description = "總數；只有帶分頁引數取數時才有值", example = "0")
    private Long total;

    @Schema(description = "SQL 結果集的列名，按列的順序；只有關係型資料來源有。查詢 0 行時也有，儲存時據此生成只含欄位名的結果樣例",
            example = "[\"id\", \"name\"]")
    private List<String> columns;

}
