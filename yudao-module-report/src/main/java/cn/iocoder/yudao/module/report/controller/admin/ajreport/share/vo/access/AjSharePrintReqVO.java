package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.access;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Schema(description = "匿名訪問 - AJ 列印範本取數 Request VO：只接受查詢引數，資料集以庫裡儲存的關聯為準")
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AjSharePrintReqVO {

    @Schema(description = "資料集查詢引數 JSON，形如 {\"資料集編碼\":{\"引數名\":\"值\"}}；只取範本關聯的資料集宣告過的引數",
            example = "{\"order_list\":{\"orderNo\":\"SO001\"}}")
    @Size(max = 8192, message = "查詢引數長度不能超過 8192")
    private String setParam;

}
