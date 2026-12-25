package cn.iocoder.yudao.module.system.controller.admin.sms.vo.template;

import cn.iocoder.yudao.framework.excel.core.annotations.DictFormat;
import cn.iocoder.yudao.framework.excel.core.convert.DictConvert;
import cn.iocoder.yudao.module.system.enums.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理後台 - 簡訊範本 Response VO")
@Data
@ExcelIgnoreUnannotated
public class SmsTemplateRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @ExcelProperty("編號")
    private Long id;

    @Schema(description = "簡訊型別，參見 SmsTemplateTypeEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "簡訊簽名", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.SMS_TEMPLATE_TYPE)
    private Integer type;

    @Schema(description = "開啟狀態，參見 CommonStatusEnum 列舉類", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty(value = "開啟狀態", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.COMMON_STATUS)
    private Integer status;

    @Schema(description = "範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "test_01")
    @ExcelProperty("範本編碼")
    private String code;

    @Schema(description = "範本名稱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudao")
    @ExcelProperty("範本名稱")
    private String name;

    @Schema(description = "範本內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "你好，{name}。你長的太{like}啦！")
    @ExcelProperty("範本內容")
    private String content;

    @Schema(description = "引數陣列", example = "name,code")
    private List<String> params;

    @Schema(description = "備註", example = "哈哈哈")
    @ExcelProperty("備註")
    private String remark;

    @Schema(description = "簡訊 API 的範本編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "4383920")
    @ExcelProperty("簡訊 API 的範本編號")
    private String apiTemplateId;

    @Schema(description = "簡訊渠道編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @ExcelProperty("簡訊渠道編號")
    private Long channelId;

    @Schema(description = "簡訊渠道編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "ALIYUN")
    @ExcelProperty(value = "簡訊渠道編碼", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.SMS_CHANNEL_CODE)
    private String channelCode;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("建立時間")
    private LocalDateTime createTime;

}
