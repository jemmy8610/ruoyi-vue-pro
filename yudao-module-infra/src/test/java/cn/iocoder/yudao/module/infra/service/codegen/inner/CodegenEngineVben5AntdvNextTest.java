package cn.iocoder.yudao.module.infra.service.codegen.inner;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenFrontTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import com.baomidou.mybatisplus.annotation.DbType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CodegenEngine} 的 Vue3 + Vben5 + Antdv Next 單元測試
 *
 * @author 芋道原始碼
 */
public class CodegenEngineVben5AntdvNextTest extends CodegenEngineAbstractTest {

    private static final Pattern ANTDV_NEXT_VALUE_IMPORT_PATTERN = Pattern.compile(
            "import\\s*\\{([^}]*)}\\s*from\\s*'antdv-next';?", Pattern.DOTALL);
    private static final Pattern RANGE_PICKER_COMPONENT_PATTERN = Pattern.compile("<RangePicker\\b");
    private static final Pattern RANGE_PICKER_HELPER_BINDING_PATTERN = Pattern.compile(
            "\\bv-bind\\s*=\\s*([\"'])\\s*getRangePickerDefaultProps\\s*\\(\\s*\\)\\s*\\1");
    private static final Pattern RANGE_PICKER_HELPER_CALL_PATTERN = Pattern.compile(
            "\\bgetRangePickerDefaultProps\\s*\\(\\s*\\)");
    private static final Pattern RANGE_PICKER_HELPER_IMPORT_PATTERN = Pattern.compile(
            "import\\s*\\{[^}]*\\bgetRangePickerDefaultProps\\b[^}]*}"
                    + "\\s*from\\s*'#/utils(?:/rangePickerProps)?';?", Pattern.DOTALL);
    private static final Pattern SCHEMA_RANGE_PICKER_COMPONENT_PATTERN = Pattern.compile(
            "\\bcomponent\\s*:\\s*([\"'])RangePicker\\1");
    private static final Pattern SCHEMA_RANGE_PICKER_HELPER_SPREAD_PATTERN = Pattern.compile(
            "\\.\\.\\.\\s*getRangePickerDefaultProps\\s*\\(\\s*\\)");

    private static final String IMPORT_FORM_PATH =
            "yudao-ui-admin-vben/src/views/infra/demo/modules/import-form.vue";
    private static final String SCHEMA_DATA_PATH =
            "yudao-ui-admin-vben/src/views/infra/demo/data.ts";
    private static final String STUDENT_CONTACT_FORM_PATH =
            "yudao-ui-admin-vben/src/views/infra/demo/modules/student-contact-form.vue";
    private static final String STUDENT_TEACHER_FORM_PATH =
            "yudao-ui-admin-vben/src/views/infra/demo/modules/student-teacher-form.vue";

    private static final List<String> INNER_TEMPLATE_PATHS = Arrays.asList(
            "codegen/vue3_vben5_antdv_next/general/views/modules/form_sub_inner.vue.vm",
            "codegen/vue3_vben5_antdv_next/general/views/modules/list_sub_inner.vue.vm",
            "codegen/vue3_vben5_antdv_next/schema/views/modules/form_sub_inner.vue.vm",
            "codegen/vue3_vben5_antdv_next/schema/views/modules/list_sub_inner.vue.vm");

    @Test
    public void testExecute_schemaMasterNormal() {
        // 呼叫
        Map<String, String> result = executeMaster(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_SCHEMA.getType(),
                CodegenTemplateTypeEnum.MASTER_NORMAL);

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertSchemaRangePickerGenerated(result);
        assertTabsGenerated(result);
    }

    @Test
    public void testExecute_schemaMasterErp() {
        // 呼叫
        Map<String, String> result = executeMaster(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_SCHEMA.getType(),
                CodegenTemplateTypeEnum.MASTER_ERP);

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertSchemaRangePickerGenerated(result);
        assertTabsGenerated(result);
    }

    @Test
    public void testExecute_schemaMasterInner() {
        // 呼叫
        Map<String, String> result = executeMaster(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_SCHEMA.getType(),
                CodegenTemplateTypeEnum.MASTER_INNER);

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertSchemaRangePickerGenerated(result);
        assertTabsGenerated(result);
    }

    @Test
    public void testExecute_generalTree() {
        // 呼叫
        Map<String, String> result = executeTree(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType());

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertRuleGenerated(result);
        assertComponentGenerated(result, "FormItem");
        assertComponentGenerated(result, "TreeSelect");
    }

    @Test
    public void testExecute_generalMasterNormal() {
        // 呼叫
        Map<String, String> result = executeMaster(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType(),
                CodegenTemplateTypeEnum.MASTER_NORMAL);

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertRuleGenerated(result);
        assertGeneralCrudComponentsGenerated(result);
        assertTabsGenerated(result);
    }

    @Test
    public void testExecute_generalMasterNormal_oneToOneJoinColumnOnlySelect() {
        // 呼叫
        Map<String, String> result = executeGeneralMasterNormalWithOneToOneJoinSelect();

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        String content = result.get(STUDENT_TEACHER_FORM_PATH);
        assertNotNull(content, STUDENT_TEACHER_FORM_PATH + "：未生成一對一子表表單");
        assertTrue(content.contains("<Select v-model:value=\"formData.studentId\""),
                STUDENT_TEACHER_FORM_PATH + "：應渲染 join 列的 Select 元件");
        assertTrue(content.contains("<SelectOption"), STUDENT_TEACHER_FORM_PATH + "：應渲染 SelectOption 元件");
        assertRootValueImport(STUDENT_TEACHER_FORM_PATH, content, "\\bSelectOption\\b");
    }

    @Test
    public void testExecute_generalMasterNormal_oneToManyJoinColumnOnlySelect() {
        // 呼叫
        Map<String, String> result = executeGeneralMasterNormalWithOneToManyJoinSelect();

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        String content = result.get(STUDENT_CONTACT_FORM_PATH);
        assertNotNull(content, STUDENT_CONTACT_FORM_PATH + "：未生成一對多子表表單");
        assertTrue(content.contains("<VxeTable"), STUDENT_CONTACT_FORM_PATH + "：應生成一對多子表表格");
        assertFalse(content.contains("<VxeColumn field=\"studentId\""),
                STUDENT_CONTACT_FORM_PATH + "：不應生成 join 列");
        assertFalse(content.contains("<Select v-model:value=\"row.studentId\""),
                STUDENT_CONTACT_FORM_PATH + "：不應渲染 join 列的 Select 元件");
        assertFalse(content.contains("<SelectOption"), STUDENT_CONTACT_FORM_PATH + "：不應渲染 SelectOption 元件");
        assertFalse(createRootImportPattern("import\\s*\\{", "\\bSelectOption\\b").matcher(content).find(),
                STUDENT_CONTACT_FORM_PATH + "：不應匯入 SelectOption 元件");
    }

    @Test
    public void testExecute_generalMasterInner() {
        // 呼叫
        Map<String, String> result = executeMaster(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType(),
                CodegenTemplateTypeEnum.MASTER_INNER);

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertRuleGenerated(result);
        assertGeneralCrudComponentsGenerated(result);
        assertTabsGenerated(result);
    }

    @Test
    public void testExecute_generalMasterErp() {
        // 呼叫
        Map<String, String> result = executeMaster(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType(),
                CodegenTemplateTypeEnum.MASTER_ERP);

        // 斷言
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        assertRuleGenerated(result);
        assertGeneralCrudComponentsGenerated(result);
        assertTabsGenerated(result);
    }

    @Test
    public void testExecute_oneImportEnable() {
        // 開啟 import 開關
        codegenProperties.setImportEnable(true);
        codegenEngine.initGlobalBindingMap();

        // 呼叫並斷言
        assertImportFormCompatibleWithAntdvNext(
                executeOne(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_SCHEMA.getType()));
        assertImportFormCompatibleWithAntdvNext(
                executeOne(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType()));
    }

    @Test
    public void testInnerTemplatesParseAntdvNext() {
        INNER_TEMPLATE_PATHS.forEach(path -> {
            String template = ResourceUtil.readUtf8Str(path);
            assertFalse(template.contains("codegen/vue3_vben5_antd/"), path + "：不應引用 Ant Design Vue 範本");
            assertTrue(template.contains("codegen/vue3_vben5_antdv_next/"), path + "：應引用 Antdv Next 範本");
        });
    }

    private Map<String, String> executeOne(Integer frontType) {
        CodegenTableDO table = getTable("student")
                .setFrontType(frontType)
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        return codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"), null, null);
    }

    private Map<String, String> executeTree(Integer frontType) {
        CodegenTableDO table = getTable("category")
                .setFrontType(frontType)
                .setTemplateType(CodegenTemplateTypeEnum.TREE.getType());
        return codegenEngine.execute(DbType.MYSQL, table, getColumnList("category"), null, null);
    }

    private Map<String, String> executeGeneralMasterNormalWithOneToOneJoinSelect() {
        return executeGeneralMasterNormalWithJoinSelect("teacher", 200L, false);
    }

    private Map<String, String> executeGeneralMasterNormalWithOneToManyJoinSelect() {
        return executeGeneralMasterNormalWithJoinSelect("contact", 100L, true);
    }

    /**
     * 生成 general 主子表（MASTER_NORMAL），子表只把關聯主表的欄位設為 select
     *
     * 用於檢查關聯欄位單獨作為 select 時，匯入判定和生成程式碼仍然正確。
     */
    private Map<String, String> executeGeneralMasterNormalWithJoinSelect(String subTableName,
                                                                         Long subJoinColumnId,
                                                                         boolean subJoinMany) {
        CodegenTableDO table = getTable("student")
                .setFrontType(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType())
                .setTemplateType(CodegenTemplateTypeEnum.MASTER_NORMAL.getType());
        CodegenTableDO subTable = getTable(subTableName)
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType())
                .setFrontType(CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL.getType())
                .setSubJoinColumnId(subJoinColumnId).setSubJoinMany(subJoinMany);
        List<CodegenColumnDO> subColumns = getColumnList(subTableName);
        // 稀疏場景：join 列是唯一的 select，避免其它 select 掩蓋 join 列對匯入判定的影響。
        subColumns.forEach(column -> {
            if (subJoinColumnId.equals(column.getId())) {
                column.setHtmlType("select");
                column.setDictType("");
            } else if ("select".equals(column.getHtmlType())) {
                column.setHtmlType("input");
            }
        });
        return codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"),
                List.of(subTable), List.of(subColumns));
    }

    private Map<String, String> executeMaster(Integer frontType, CodegenTemplateTypeEnum templateType) {
        // 準備引數
        CodegenTableDO table = getTable("student")
                .setFrontType(frontType)
                .setTemplateType(templateType.getType());
        List<CodegenColumnDO> columns = getColumnList("student");
        // 準備引數（子表）
        CodegenTableDO contactTable = getTable("contact")
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType())
                .setFrontType(frontType)
                .setSubJoinColumnId(100L).setSubJoinMany(true);
        List<CodegenColumnDO> contactColumns = getColumnList("contact");
        // 準備引數（班主任）
        CodegenTableDO teacherTable = getTable("teacher")
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType())
                .setFrontType(frontType)
                .setSubJoinColumnId(200L).setSubJoinMany(false);
        List<CodegenColumnDO> teacherColumns = getColumnList("teacher");

        // 呼叫
        return codegenEngine.execute(DbType.MYSQL, table, columns,
                Arrays.asList(contactTable, teacherTable), Arrays.asList(contactColumns, teacherColumns));
    }

    /**
     * 斷言生成程式碼符合 antdv-next 的用法
     *
     * 覆蓋三類約定。不使用舊依賴和深層路徑，根匯入有序且與實際使用一致，RangePicker 都帶上預設屬性輔助函式。
     */
    private static void assertGeneratedCodeCompatibleWithAntdvNext(Map<String, String> result) {
        // 1. 至少有一個檔案從 antdv-next 匯入
        assertTrue(result.values().stream().anyMatch(content -> content.contains("from 'antdv-next")),
                "生成結果應使用 antdv-next");
        result.forEach((filePath, content) -> {
            // 2. 不使用 ant-design-vue、未匯出的深層路徑和 Form.Item 寫法
            assertFalse(content.contains("ant-design-vue"), filePath + "：不應使用 ant-design-vue");
            assertFalse(content.contains("antdv-next/es/"), filePath + "：不應使用未匯出的 antdv-next 深層路徑");
            assertFalse(content.contains("<Form.Item"), filePath + "：不應使用 Form.Item");
            assertFalse(content.contains("</Form.Item>"), filePath + "：不應使用 Form.Item");
            // 3. 根匯入按 natural 順序排列，且匯入的元件、型別都被實際使用
            assertRootValueImportsSorted(filePath, content);
            assertRootValueImportMatchesUsage(filePath, content,
                    "\\bDateRangePicker\\s+as\\s+RangePicker\\b", "<RangePicker\\b", "RangePicker");
            assertRootValueImportMatchesUsage(filePath, content,
                    "\\bFormItem\\b", "<FormItem\\b", "FormItem");
            assertRootValueImportMatchesUsage(filePath, content,
                    "\\bSelectOption\\b", "<SelectOption\\b", "SelectOption");
            assertRootValueImportMatchesUsage(filePath, content,
                    "\\bTabPane\\b", "<TabPane\\b", "TabPane");
            assertRootValueImportMatchesUsage(filePath, content,
                    "\\bTabs\\b", "<Tabs\\b", "Tabs");
            assertRootTypeImportMatchesUsage(filePath, content,
                    "\\bRule\\b", "\\bRule\\b", "Rule");
            // 4. RangePicker 的預設屬性輔助函式。Vue 範本按元件繫結核對，TypeScript schema 按屬性展開核對
            assertRangePickerHelperImportMatchesUsage(filePath, content);
            if (filePath.endsWith(".vue")) {
                assertRangePickerHelperBindingMatchesComponent(filePath, content);
            } else if (filePath.endsWith(".ts")) {
                assertSchemaRangePickerHelperMatchesComponent(filePath, content);
            }
        });
    }

    private static void assertImportFormCompatibleWithAntdvNext(Map<String, String> result) {
        assertGeneratedCodeCompatibleWithAntdvNext(result);
        String content = result.get(IMPORT_FORM_PATH);
        assertNotNull(content, IMPORT_FORM_PATH + "：未生成匯入表單");
        assertTrue(content.contains("<Upload"), IMPORT_FORM_PATH + "：應生成 Upload 元件");
        assertRootValueImport(IMPORT_FORM_PATH, content, "\\bUpload\\b");
        assertTrue(content.contains("beforeUpload(file: File)"), IMPORT_FORM_PATH + "：上傳引數應使用原生 File 型別");
        assertFalse(content.contains("UploadFile"), IMPORT_FORM_PATH + "：不應使用上傳列表項型別 UploadFile");
        assertFalse(content.contains("as unknown as File"), IMPORT_FORM_PATH + "：不應透過雙重斷言轉換上傳檔案");
        assertFalse(content.contains("FileType"), IMPORT_FORM_PATH + "：不應繼續使用舊 FileType");
    }

    private static void assertTabsGenerated(Map<String, String> result) {
        assertComponentGenerated(result, "Tabs");
        assertComponentGenerated(result, "TabPane");
    }

    private static void assertGeneralCrudComponentsGenerated(Map<String, String> result) {
        assertComponentGenerated(result, "FormItem");
        assertComponentGenerated(result, "RangePicker");
        assertComponentGenerated(result, "SelectOption");
    }

    private static void assertRuleGenerated(Map<String, String> result) {
        assertTrue(result.values().stream().map(CodegenEngineVben5AntdvNextTest::removeAntdvNextRootImports)
                        .anyMatch(content -> Pattern.compile("\\bRule\\b").matcher(content).find()),
                "生成結果應包含 Rule 型別驗證規則");
    }

    private static void assertSchemaRangePickerGenerated(Map<String, String> result) {
        String content = result.get(SCHEMA_DATA_PATH);
        assertNotNull(content, SCHEMA_DATA_PATH + "：未生成 Schema 配置");
        long componentCount = countMatches(SCHEMA_RANGE_PICKER_COMPONENT_PATTERN, content);
        assertTrue(componentCount > 0, SCHEMA_DATA_PATH + "：應生成 RangePicker 元件配置");
    }

    private static void assertComponentGenerated(Map<String, String> result, String component) {
        assertTrue(result.values().stream().anyMatch(content -> content.contains("<" + component)),
                "生成結果應包含 " + component + " 元件");
    }

    private static void assertRootValueImportMatchesUsage(String filePath, String content,
                                                           String expectedImportRegex, String usageRegex,
                                                           String bindingName) {
        assertRootImportMatchesUsage(filePath, content, "import\\s*\\{", expectedImportRegex,
                usageRegex, bindingName);
    }

    private static void assertRootTypeImportMatchesUsage(String filePath, String content,
                                                          String expectedImportRegex, String usageRegex,
                                                          String bindingName) {
        assertRootImportMatchesUsage(filePath, content, "import\\s+type\\s*\\{", expectedImportRegex,
                usageRegex, bindingName);
    }

    /**
     * 斷言某個名稱從 antdv-next 根匯入，當且僅當去掉根匯入語句後的正文裡用到了它
     *
     * 缺少匯入和多餘的孤立匯入都會失敗。
     */
    private static void assertRootImportMatchesUsage(String filePath, String content, String importPrefix,
                                                      String expectedImportRegex, String usageRegex,
                                                      String bindingName) {
        boolean imported = createRootImportPattern(importPrefix, expectedImportRegex).matcher(content).find();
        boolean used = Pattern.compile(usageRegex).matcher(removeAntdvNextRootImports(content)).find();
        assertEquals(used, imported, filePath + "：" + bindingName + (used ? " 缺少合法根匯入" : " 存在孤立根匯入"));
    }

    private static String removeAntdvNextRootImports(String content) {
        Pattern pattern = Pattern.compile("import\\s+(?:type\\s+)?\\{[^}]*}\\s*from\\s*'antdv-next';?",
                Pattern.DOTALL);
        return pattern.matcher(content).replaceAll("");
    }

    private static void assertRootValueImport(String filePath, String content, String expectedRegex) {
        assertRootImport(filePath, content, "import\\s*\\{", expectedRegex);
    }

    private static void assertRootValueImportsSorted(String filePath, String content) {
        var matcher = ANTDV_NEXT_VALUE_IMPORT_PATTERN.matcher(content);
        while (matcher.find()) {
            List<String> actual = Arrays.stream(matcher.group(1).split(","))
                    .map(String::trim)
                    .filter(item -> !item.isEmpty())
                    .map(item -> item.replaceFirst("^.*\\s+as\\s+", ""))
                    .toList();
            List<String> expected = actual.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
            assertEquals(expected, actual, filePath + "：antdv-next 命名匯入未按 natural 順序排列");
        }
    }

    private static void assertRangePickerHelperImportMatchesUsage(String filePath, String content) {
        boolean imported = RANGE_PICKER_HELPER_IMPORT_PATTERN.matcher(content).find();
        boolean called = RANGE_PICKER_HELPER_CALL_PATTERN.matcher(content).find();
        assertEquals(called, imported,
                filePath + "：getRangePickerDefaultProps() 呼叫與匯入不一致");
    }

    private static void assertRangePickerHelperBindingMatchesComponent(String filePath, String content) {
        long componentCount = countMatches(RANGE_PICKER_COMPONENT_PATTERN, content);
        long bindingCount = countMatches(RANGE_PICKER_HELPER_BINDING_PATTERN, content);
        assertEquals(componentCount, bindingCount,
                filePath + "：RangePicker 與 getRangePickerDefaultProps() 繫結數量不一致");
    }

    private static void assertSchemaRangePickerHelperMatchesComponent(String filePath, String content) {
        long componentCount = countMatches(SCHEMA_RANGE_PICKER_COMPONENT_PATTERN, content);
        long helperSpreadCount = countMatches(SCHEMA_RANGE_PICKER_HELPER_SPREAD_PATTERN, content);
        assertEquals(componentCount, helperSpreadCount,
                filePath + "：Schema RangePicker 與 getRangePickerDefaultProps() 展開數量不一致");
    }

    private static long countMatches(Pattern pattern, String content) {
        return pattern.matcher(content).results().count();
    }

    private static void assertRootImport(String filePath, String content, String importPrefix, String expectedRegex) {
        Pattern pattern = createRootImportPattern(importPrefix, expectedRegex);
        assertTrue(pattern.matcher(content).find(), filePath + "：缺少合法的 antdv-next 根匯入 " + expectedRegex);
    }

    private static Pattern createRootImportPattern(String importPrefix, String expectedRegex) {
        return Pattern.compile(importPrefix + "[^}]*" + expectedRegex
                + "[^}]*}\\s*from\\s*'antdv-next';?", Pattern.DOTALL);
    }

}
