package cn.iocoder.yudao.module.infra.dal.dataobject.codegen;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenColumnHtmlTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenColumnListConditionEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.generator.config.po.TableField;
import lombok.Data;

/**
 * 程式碼產生 column 欄位定義
 *
 * @author 芋道原始碼
 */
@TableName(value = "infra_codegen_column", autoResultMap = true)
@KeySequence("infra_codegen_column_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class CodegenColumnDO extends BaseDO {

    /**
     * ID 編號
     */
    @TableId
    private Long id;
    /**
     * 表編號
     * <p>
     * 關聯 {@link CodegenTableDO#getId()}
     */
    private Long tableId;

    // ========== 表相關欄位 ==========

    /**
     * 欄位名
     *
     * 關聯 {@link TableField#getName()}
     */
    private String columnName;
    /**
     * 資料庫欄位型別
     *
     * 關聯 {@link TableField.MetaInfo#getJdbcType()}
     */
    private String dataType;
    /**
     * 欄位描述
     *
     * 關聯 {@link TableField#getComment()}
     */
    private String columnComment;
    /**
     * 是否允許為空
     *
     * 關聯 {@link TableField.MetaInfo#isNullable()}
     */
    private Boolean nullable;
    /**
     * 是否主鍵
     *
     * 關聯 {@link TableField#isKeyFlag()}
     */
    private Boolean primaryKey;
    /**
     * 排序
     */
    private Integer ordinalPosition;

    // ========== Java 相關欄位 ==========

    /**
     * Java 屬性型別
     *
     * 例如說 String、Boolean 等等
     *
     * 關聯 {@link TableField#getColumnType()}
     */
    private String javaType;
    /**
     * Java 屬性名
     *
     * 關聯 {@link TableField#getPropertyName()}
     */
    private String javaField;
    /**
     * 字典型別
     * <p>
     * 關聯 DictTypeDO 的 type 屬性
     */
    private String dictType;
    /**
     * 資料示例，主要用於生成 Swagger 註解的 example 欄位
     */
    private String example;

    // ========== CRUD 相關欄位 ==========

    /**
     * 是否為 Create 建立操作的欄位
     */
    private Boolean createOperation;
    /**
     * 是否為 Update 更新操作的欄位
     */
    private Boolean updateOperation;
    /**
     * 是否為 List 查詢操作的欄位
     */
    private Boolean listOperation;
    /**
     * List 查詢操作的條件型別
     * <p>
     * 列舉 {@link CodegenColumnListConditionEnum}
     */
    private String listOperationCondition;
    /**
     * 是否為 List 查詢操作的返回欄位
     */
    private Boolean listOperationResult;

    // ========== UI 相關欄位 ==========

    /**
     * 顯示型別
     * <p>
     * 列舉 {@link CodegenColumnHtmlTypeEnum}
     */
    private String htmlType;

}
