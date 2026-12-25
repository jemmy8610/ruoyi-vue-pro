package cn.iocoder.yudao.module.infra.controller.admin.logger.vo.apierrorlog;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.infra.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - API 錯誤日誌 Response VO")
@Data
@ExcelIgnoreUnannotated
public class ApiErrorLogRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("編號")
    private Long id;

    @Schema(description = "鏈路追蹤編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "66600cb6-7852-11eb-9439-0242ac130002")
    @ExcelProperty("鏈路追蹤編號")
    private String traceId;

    @Schema(description = "使用者編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "666")
    @ExcelProperty("使用者編號")
    private Long userId;

    @Schema(description = "使用者型別", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "使用者型別", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.USER_TYPE)
    private Integer userType;

    @Schema(description = "應用名", requiredMode = Schema.RequiredMode.REQUIRED, example = "dashboard")
    @ExcelProperty("應用名")
    private String applicationName;

    @Schema(description = "請求方法名", requiredMode = Schema.RequiredMode.REQUIRED, example = "GET")
    @ExcelProperty("請求方法名")
    private String requestMethod;

    @Schema(description = "請求地址", requiredMode = Schema.RequiredMode.REQUIRED, example = "/xx/yy")
    @ExcelProperty("請求地址")
    private String requestUrl;

    @Schema(description = "請求引數", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("請求引數")
    private String requestParams;

    @Schema(description = "使用者 IP", requiredMode = Schema.RequiredMode.REQUIRED, example = "127.0.0.1")
    @ExcelProperty("使用者 IP")
    private String userIp;

    @Schema(description = "瀏覽器 UA", requiredMode = Schema.RequiredMode.REQUIRED, example = "Mozilla/5.0")
    @ExcelProperty("瀏覽器 UA")
    private String userAgent;

    @Schema(description = "異常發生時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常發生時間")
    private LocalDateTime exceptionTime;

    @Schema(description = "異常名", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常名")
    private String exceptionName;

    @Schema(description = "異常導致的訊息", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常導致的訊息")
    private String exceptionMessage;

    @Schema(description = "異常導致的根訊息", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常導致的根訊息")
    private String exceptionRootCauseMessage;

    @Schema(description = "異常的棧軌跡", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常的棧軌跡")
    private String exceptionStackTrace;

    @Schema(description = "異常發生的類全名", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常發生的類全名")
    private String exceptionClassName;

    @Schema(description = "異常發生的類檔案", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常發生的類檔案")
    private String exceptionFileName;

    @Schema(description = "異常發生的方法名", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常發生的方法名")
    private String exceptionMethodName;

    @Schema(description = "異常發生的方法所在行", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("異常發生的方法所在行")
    private Integer exceptionLineNumber;

    @Schema(description = "處理狀態", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @ExcelProperty(value = "處理狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.API_ERROR_LOG_PROCESS_STATUS)
    private Integer processStatus;

    @Schema(description = "處理時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("處理時間")
    private LocalDateTime processTime;

    @Schema(description = "處理使用者編號", example = "233")
    @ExcelProperty("處理使用者編號")
    private Integer processUserId;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
