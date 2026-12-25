package cn.iocoder.yudao.module.infra.service.codegen.inner;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenColumnHtmlTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenColumnListConditionEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import com.baomidou.mybatisplus.generator.config.po.TableField;
import com.baomidou.mybatisplus.generator.config.po.TableInfo;
import com.baomidou.mybatisplus.generator.config.rules.IColumnType;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Sets;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

import static cn.hutool.core.text.CharSequenceUtil.*;
import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.hutool.core.util.RandomUtil.randomInt;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;

/**
 * 程式碼產生器的 Builder，負責：
 * 1. 將資料庫的表 {@link TableInfo} 定義，構建成 {@link CodegenTableDO}
 * 2. 將資料庫的列 {@link TableField} 構定義，建成 {@link CodegenColumnDO}
 */
@Component
public class CodegenBuilder {

    /**
     * 欄位名與 {@link CodegenColumnListConditionEnum} 的預設對映
     * 注意，欄位的匹配以字尾的方式
     */
    private static final Map<String, CodegenColumnListConditionEnum> COLUMN_LIST_OPERATION_CONDITION_MAPPINGS =
            MapUtil.<String, CodegenColumnListConditionEnum>builder()
                    .put("name", CodegenColumnListConditionEnum.LIKE)
                    .put("time", CodegenColumnListConditionEnum.BETWEEN)
                    .put("date", CodegenColumnListConditionEnum.BETWEEN)
                    .build();

    /**
     * 欄位名與 {@link CodegenColumnHtmlTypeEnum} 的預設對映
     * 注意，欄位的匹配以字尾的方式
     */
    private static final Map<String, CodegenColumnHtmlTypeEnum> COLUMN_HTML_TYPE_MAPPINGS =
            MapUtil.<String, CodegenColumnHtmlTypeEnum>builder()
                    .put("status", CodegenColumnHtmlTypeEnum.RADIO)
                    .put("sex", CodegenColumnHtmlTypeEnum.RADIO)
                    .put("type", CodegenColumnHtmlTypeEnum.SELECT)
                    .put("image", CodegenColumnHtmlTypeEnum.IMAGE_UPLOAD)
                    .put("file", CodegenColumnHtmlTypeEnum.FILE_UPLOAD)
                    .put("content", CodegenColumnHtmlTypeEnum.EDITOR)
                    .put("description", CodegenColumnHtmlTypeEnum.EDITOR)
                    .put("demo", CodegenColumnHtmlTypeEnum.EDITOR)
                    .put("time", CodegenColumnHtmlTypeEnum.DATETIME)
                    .put("date", CodegenColumnHtmlTypeEnum.DATETIME)
                    .build();

    /**
     * 多租戶編號的欄位名
     */
    public static final String TENANT_ID_FIELD = "tenantId";
    /**
     * {@link cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO} 的欄位
     */
    public static final Set<String> BASE_DO_FIELDS = new HashSet<>();
    /**
     * 新增操作，不需要傳遞的欄位
     */
    private static final Set<String> CREATE_OPERATION_EXCLUDE_COLUMN = Sets.newHashSet("id");
    /**
     * 修改操作，不需要傳遞的欄位
     */
    private static final Set<String> UPDATE_OPERATION_EXCLUDE_COLUMN = Sets.newHashSet();
    /**
     * 列表操作的條件，不需要傳遞的欄位
     */
    private static final Set<String> LIST_OPERATION_EXCLUDE_COLUMN = Sets.newHashSet("id");
    /**
     * 列表操作的結果，不需要返回的欄位
     */
    private static final Set<String> LIST_OPERATION_RESULT_EXCLUDE_COLUMN = Sets.newHashSet();

    static {
        Arrays.stream(ReflectUtil.getFields(BaseDO.class)).forEach(field -> BASE_DO_FIELDS.add(field.getName()));
        BASE_DO_FIELDS.add(TENANT_ID_FIELD);
        // 處理 OPERATION 相關的欄位
        CREATE_OPERATION_EXCLUDE_COLUMN.addAll(BASE_DO_FIELDS);
        UPDATE_OPERATION_EXCLUDE_COLUMN.addAll(BASE_DO_FIELDS);
        LIST_OPERATION_EXCLUDE_COLUMN.addAll(BASE_DO_FIELDS);
        LIST_OPERATION_EXCLUDE_COLUMN.remove("createTime"); // 建立時間，還是可能需要傳遞的
        LIST_OPERATION_RESULT_EXCLUDE_COLUMN.addAll(BASE_DO_FIELDS);
        LIST_OPERATION_RESULT_EXCLUDE_COLUMN.remove("createTime"); // 建立時間，還是需要返回的
    }

    /**
     * 將資料庫的表 {@link TableInfo} 構建成 {@link CodegenTableDO}
     *
     * 表定義只取表名和表註解，其餘欄位由 {@link #initTableDefault(CodegenTableDO)} 初始化
     *
     * @param tableInfo 資料庫的表
     * @return 表定義
     */
    public CodegenTableDO buildTable(TableInfo tableInfo) {
        CodegenTableDO table = new CodegenTableDO()
                .setTableName(tableInfo.getName()).setTableComment(tableInfo.getComment());
        initTableDefault(table);
        return table;
    }

    /**
     * 初始化 Table 表的預設欄位
     *
     * @param table 表定義
     */
    private void initTableDefault(CodegenTableDO table) {
        // 以 system_dept 舉例子。moduleName 為 system、businessName 為 dept、className 為 Dept
        // 如果希望以 System 字首，則可以手動在【程式碼產生 - 修改產生設定 - 基本資訊】，將實體類名稱改為 SystemDept 即可
        String tableName = table.getTableName().toLowerCase();
        // 第一步，_ 字首的前面，作為 module 名字；第二步，moduleName 必須小寫；
        table.setModuleName(subBefore(tableName, '_', false).toLowerCase());
        // 第一步，第一個 _ 字首的後面，作為 module 名字; 第二步，可能存在多個 _ 的情況，轉換成駝峰; 第三步，businessName 必須小寫；
        table.setBusinessName(toCamelCase(subAfter(tableName, '_', false)).toLowerCase());
        // 駝峰 + 首字母大寫；第一步，第一個 _ 字首的後面，作為 class 名字；第二步，駝峰命名
        table.setClassName(upperFirst(toCamelCase(subAfter(tableName, '_', false))));
        // 去除結尾的表，作為類描述；註解中的英文引號替換為中文引號，避免破壞生成程式碼中的字串字面量
        table.setClassComment(StrUtil.removeSuffixIgnoreCase(sanitizeComment(table.getTableComment()), "表"));
        table.setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
    }

    public List<CodegenColumnDO> buildColumns(Long tableId, List<TableField> tableFields) {
        List<CodegenColumnDO> columns = convertList(tableFields, this::buildColumn);
        int index = 1;
        for (CodegenColumnDO column : columns) {
            column.setTableId(tableId);
            column.setOrdinalPosition(index++);
            column.setColumnComment(sanitizeComment(column.getColumnComment()));
            // 特殊處理：Byte => Integer
            if (Byte.class.getSimpleName().equals(column.getJavaType())) {
                column.setJavaType(Integer.class.getSimpleName());
            }
            // 初始化 Column 列的預設欄位
            processColumnOperation(column); // 處理 CRUD 相關的欄位的預設值
            processColumnUI(column); // 處理 UI 相關的欄位的預設值
            processColumnExample(column); // 處理欄位的 swagger example 示例
        }
        return columns;
    }

    /**
     * 將資料庫的列 {@link TableField} 轉換成 {@link CodegenColumnDO}，只帶表結構相關的欄位
     *
     * 資料型別、是否可空取自 metaInfo，Java 型別取自 columnType；columnType 為空時 Java 型別保持為空
     *
     * @param tableField 資料庫的列
     * @return 欄位定義
     */
    private CodegenColumnDO buildColumn(TableField tableField) {
        TableField.MetaInfo metaInfo = tableField.getMetaInfo();
        IColumnType columnType = tableField.getColumnType();
        return new CodegenColumnDO()
                .setColumnName(tableField.getName())
                .setDataType(metaInfo.getJdbcType().name())
                .setColumnComment(tableField.getComment())
                .setNullable(metaInfo.isNullable())
                .setPrimaryKey(tableField.isKeyFlag())
                .setJavaType(columnType != null ? columnType.getType() : null)
                .setJavaField(tableField.getPropertyName());
    }

    /**
     * 按欄位名和是否主鍵，設定新增、修改、列表查詢、列表結果的預設開關
     *
     * 主鍵新增時不傳，修改時必傳，不作為列表查詢條件。查詢條件按欄位名字尾匹配，未匹配時使用等於。
     *
     * @param column 欄位
     */
    private void processColumnOperation(CodegenColumnDO column) {
        // 處理 createOperation 欄位
        column.setCreateOperation(!CREATE_OPERATION_EXCLUDE_COLUMN.contains(column.getJavaField())
                && !column.getPrimaryKey()); // 對於主鍵，建立時無需傳遞
        // 處理 updateOperation 欄位
        column.setUpdateOperation(!UPDATE_OPERATION_EXCLUDE_COLUMN.contains(column.getJavaField())
                || column.getPrimaryKey()); // 對於主鍵，更新時需要傳遞
        // 處理 listOperation 欄位
        column.setListOperation(!LIST_OPERATION_EXCLUDE_COLUMN.contains(column.getJavaField())
                && !column.getPrimaryKey()); // 對於主鍵，列表過濾不需要傳遞
        // 處理 listOperationCondition 欄位
        COLUMN_LIST_OPERATION_CONDITION_MAPPINGS.entrySet().stream()
                .filter(entry -> StrUtil.endWithIgnoreCase(column.getJavaField(), entry.getKey()))
                .findFirst().ifPresent(entry -> column.setListOperationCondition(entry.getValue().getCondition()));
        if (column.getListOperationCondition() == null) {
            column.setListOperationCondition(CodegenColumnListConditionEnum.EQ.getCondition());
        }
        // 處理 listOperationResult 欄位
        column.setListOperationResult(!LIST_OPERATION_RESULT_EXCLUDE_COLUMN.contains(column.getJavaField()));
    }

    /**
     * 按欄位名字尾和 Java 型別，設定前端的預設顯示型別
     *
     * Java 型別的規則優先於欄位名字尾。都未匹配時使用文字框。
     *
     * @param column 欄位
     */
    private void processColumnUI(CodegenColumnDO column) {
        // 基於字尾進行匹配
        COLUMN_HTML_TYPE_MAPPINGS.entrySet().stream()
                .filter(entry -> StrUtil.endWithIgnoreCase(column.getJavaField(), entry.getKey()))
                .findFirst().ifPresent(entry -> column.setHtmlType(entry.getValue().getType()));
        // 如果是 Boolean 型別時，設定為 radio 型別.
        if (Boolean.class.getSimpleName().equals(column.getJavaType())) {
            column.setHtmlType(CodegenColumnHtmlTypeEnum.RADIO.getType());
        }
        // 如果是 LocalDateTime 型別，則設定為 datetime 型別
        if (LocalDateTime.class.getSimpleName().equals(column.getJavaType())) {
            column.setHtmlType(CodegenColumnHtmlTypeEnum.DATETIME.getType());
        }
        // 兜底，設定預設為 input 型別
        if (column.getHtmlType() == null) {
            column.setHtmlType(CodegenColumnHtmlTypeEnum.INPUT.getType());
        }
    }

    /**
     * 處理欄位的 swagger example 示例
     *
     * @param column 欄位
     */
    private void processColumnExample(CodegenColumnDO column) {
        // id、price、count 等可能是整數的字尾
        if (StrUtil.endWithAnyIgnoreCase(column.getJavaField(), "id", "price", "count")) {
            column.setExample(String.valueOf(randomInt(1, Short.MAX_VALUE)));
            return;
        }
        // name
        if (StrUtil.endWithIgnoreCase(column.getJavaField(), "name")) {
            column.setExample(randomEle(new String[]{"張三", "李四", "王五", "趙六", "芋艿"}));
            return;
        }
        // status
        if (StrUtil.endWithAnyIgnoreCase(column.getJavaField(), "status", "type")) {
            column.setExample(randomEle(new String[]{"1", "2"}));
            return;
        }
        // url
        if (StrUtil.endWithIgnoreCase(column.getColumnName(), "url")) {
            column.setExample("https://www.iocoder.cn");
            return;
        }
        // reason
        if (StrUtil.endWithIgnoreCase(column.getColumnName(), "reason")) {
            column.setExample(randomEle(new String[]{"不喜歡", "不對", "不好", "不香"}));
            return;
        }
        // description、memo、remark
        if (StrUtil.endWithAnyIgnoreCase(column.getColumnName(), "description", "memo", "remark")) {
            column.setExample(randomEle(new String[]{"你猜", "隨便", "你說的對"}));
        }
    }

    /**
     * 將註解中的英文引號替換為中文引號，避免破壞生成程式碼中的字串字面量
     *
     * @param comment 原始註解
     * @return 清理後的註解
     */
    @VisibleForTesting
    String sanitizeComment(String comment) {
        if (StrUtil.isEmpty(comment)) {
            return comment;
        }
        return comment.replace('"', '“').replace('\'', '‘');
    }

}
