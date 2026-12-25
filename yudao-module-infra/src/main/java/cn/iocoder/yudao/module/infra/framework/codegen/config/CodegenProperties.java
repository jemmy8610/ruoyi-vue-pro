package cn.iocoder.yudao.module.infra.framework.codegen.config;

import cn.iocoder.yudao.module.infra.enums.codegen.CodegenFrontTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenVOTypeEnum;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Collection;

@ConfigurationProperties(prefix = "yudao.codegen")
@Validated
@Data
public class CodegenProperties {

    /**
     * 生成的 Java 程式碼的基礎包
     */
    @NotNull(message = "Java 程式碼的基礎包不能為空")
    private String basePackage;

    /**
     * 資料庫名陣列
     */
    @NotEmpty(message = "資料庫不能為空")
    private Collection<String> dbSchemas;

    /**
     * 程式碼產生的前端型別（預設）
     *
     * 列舉 {@link CodegenFrontTypeEnum#getType()}
     */
    @NotNull(message = "程式碼產生的前端型別不能為空")
    private Integer frontType;

    /**
     * 程式碼產生的 VO 型別
     *
     * 列舉 {@link CodegenVOTypeEnum#getType()}
     */
    @NotNull(message = "程式碼產生的 VO 型別不能為空")
    private Integer voType;

    /**
     * 是否生成批次刪除介面
     */
    @NotNull(message = "是否生成批次刪除介面不能為空")
    private Boolean deleteBatchEnable;

    /**
     * 是否生成單元測試
     */
    @NotNull(message = "是否生成單元測試不能為空")
    private Boolean unitTestEnable;

    /**
     * 是否生成 Excel 匯入介面
     */
    @NotNull(message = "是否生成 Excel 匯入介面不能為空")
    private Boolean importEnable;

}
