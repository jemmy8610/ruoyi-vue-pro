package cn.iocoder.yudao.module.infra.controller.admin.logger.vo.apiaccesslog;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.infra.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - API 存取日誌 Response VO")
@Data
@ExcelIgnoreUnannotated
public class ApiAccessLogRespVO {

    @Schema(description = "日誌主鍵", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("日誌主鍵")
    private Long id;

    @Schema(description = "鏈路追蹤編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "66600cb6-7852-11eb-9439-0242ac130002")
    @ExcelProperty("鏈路追蹤編號")
    private String traceId;

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "666")
    @ExcelProperty("使用者編號")
    private Long userId;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @ExcelProperty(value = "使用者型別", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.USER_TYPE)
    private Integer userType;

    @Schema(description = "應用名", requiredMode = Schema.RequiredMode.REQUIRED, example = "dashboard")
    @ExcelProperty("應用名")
    private String applicationName;

    @Schema(description = "請求方法名", requiredMode = Schema.RequiredMode.REQUIRED, example = "GET")
    @ExcelProperty("請求方法名")
    private String requestMethod;

    @Schema(description = "請求地址", requiredMode = Schema.RequiredMode.REQUIRED, example = "/xxx/yyy")
    @ExcelProperty("請求地址")
    private String requestUrl;

    @Schema(description = "請求引數")
    @ExcelProperty("請求引數")
    private String requestParams;

    @Schema(description = "響應結果")
    @ExcelProperty("響應結果")
    private String responseBody;

    @Schema(description = "使用者 IP", requiredMode = Schema.RequiredMode.REQUIRED, example = "127.0.0.1")
    @ExcelProperty("使用者 IP")
    private String userIp;

    @Schema(description = "瀏覽器 UA", requiredMode = Schema.RequiredMode.REQUIRED, example = "Mozilla/5.0")
    @ExcelProperty("瀏覽器 UA")
    private String userAgent;

    @Schema(description = "操作模組", requiredMode = Schema.RequiredMode.REQUIRED, example = "商品模組")
    @ExcelProperty("操作模組")
    private String operateModule;

    @Schema(description = "操作名", requiredMode = Schema.RequiredMode.REQUIRED, example = "建立商品")
    @ExcelProperty("操作名")
    private String operateName;

    @Schema(description = "操作分類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "操作分類", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.OPERATE_TYPE)
    private Integer operateType;

    @Schema(description = "開始請求時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("開始請求時間")
    private LocalDateTime beginTime;

    @Schema(description = "結束請求時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("結束請求時間")
    private LocalDateTime endTime;

    @Schema(description = "執行時長", requiredMode = Schema.RequiredMode.REQUIRED, example = "100")
    @ExcelProperty("執行時長")
    private Integer duration;

    @Schema(description = "結果碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @ExcelProperty("結果碼")
    private Integer resultCode;

    @Schema(description = "結果提示", example = "芋道原始碼，牛逼！")
    @ExcelProperty("結果提示")
    private String resultMsg;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
