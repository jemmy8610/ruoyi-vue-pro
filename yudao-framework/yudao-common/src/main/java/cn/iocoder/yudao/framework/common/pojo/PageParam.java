package cn.iocoder.yudao.framework.common.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;

@Schema(description="分頁引數")
@Data
public class PageParam implements Serializable {

    private static final Integer PAGE_NO = 1;
    private static final Integer PAGE_SIZE = 10;

    /**
     * 每頁條數 - 不分頁
     *
     * 例如說，匯出介面，可以設定 {@link #pageSize} 為 -1 不分頁，查詢所有資料。
     */
    public static final Integer PAGE_SIZE_NONE = -1;

    @Schema(description = "頁碼，從 1 開始", requiredMode = Schema.RequiredMode.REQUIRED,example = "1")
    @NotNull(message = "頁碼不能為空")
    @Min(value = 1, message = "頁碼最小值為 1")
    private Integer pageNo = PAGE_NO;

    @Schema(description = "每頁條數，最大值為 200", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "每頁條數不能為空")
    @Min(value = 1, message = "每頁條數最小值為 1")
    @Max(value = 200, message = "每頁條數最大值為 200")
    private Integer pageSize = PAGE_SIZE;

}
