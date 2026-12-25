package cn.iocoder.yudao.module.infra.service.codegen.inner;

import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenFrontTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import com.baomidou.mybatisplus.annotation.DbType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link CodegenEngine} 的前端元件契約迴歸測試
 *
 * @author 芋道原始碼
 */
public class CodegenEngineFrontendContractTest extends CodegenEngineAbstractTest {

    @ParameterizedTest
    @EnumSource(value = CodegenFrontTypeEnum.class, names = {
            "VUE3_VBEN5_ANTD_SCHEMA", "VUE3_VBEN5_ANTDV_NEXT_SCHEMA", "VUE3_VBEN5_EP_SCHEMA"})
    public void testExecute_dictionaryControls(CodegenFrontTypeEnum frontType) {
        // 準備引數：同一字典的多選、單選和數字必填欄位
        CodegenTableDO table = getTable("student").setFrontType(frontType.getType())
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        List<CodegenColumnDO> columns = getColumnList("student");
        columns.add(new CodegenColumnDO().setJavaField("tags").setJavaType("String")
                .setColumnComment("標籤").setDictType("system_user_sex").setHtmlType("checkbox")
                .setCreateOperation(true).setUpdateOperation(true).setNullable(false).setPrimaryKey(false));
        columns.add(new CodegenColumnDO().setJavaField("status").setJavaType("Integer")
                .setColumnComment("狀態").setDictType("system_user_sex").setHtmlType("radio")
                .setCreateOperation(true).setUpdateOperation(true).setNullable(false).setPrimaryKey(false));
        columns.add(new CodegenColumnDO().setJavaField("amount").setJavaType("Integer")
                .setColumnComment("金額").setHtmlType("inputNumber").setDictType("")
                .setCreateOperation(true).setUpdateOperation(true).setNullable(false).setPrimaryKey(false));

        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, columns, null, null);
        // 除錯用：匯出真實生成結果，供前端元件驗證
        String outputPath = System.getProperty("codegen.contractOutput");
        if (outputPath != null) {
            writeResult(result, outputPath + "/" + frontType.name());
        }
        // 斷言：組選項不能變成 boolean Checkbox，必填數字不能被 Zod 推導為 null
        String data = findFile(result, "/data.ts");
        assertTrue(data.contains("component: 'CheckboxGroup'"));
        assertFalse(data.contains("component: 'Checkbox',"));
        assertTrue(data.contains("rules: 'required'"));
        assertFalse(data.contains("z.number("));
        if (frontType == CodegenFrontTypeEnum.VUE3_VBEN5_EP_SCHEMA) {
            assertTrue(data.contains("isButton: true"));
            assertFalse(data.contains("buttonStyle:"));
            assertFalse(data.contains("optionType:"));
            assertFalse(data.contains("allowClear:"));
        } else {
            assertTrue(data.contains("optionType: 'button'"));
            assertFalse(data.contains("clearable:"));
        }
    }

    @Test
    public void testExecute_eleTreeParentSelectable() {
        // 準備引數
        CodegenTableDO table = getTable("category").setFrontType(CodegenFrontTypeEnum.VUE3_VBEN5_EP_SCHEMA.getType())
                .setTemplateType(CodegenTemplateTypeEnum.TREE.getType());
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("category"), null, null);
        // 斷言：父節點可作為上級，使用 Element Plus 屬性
        String data = findFile(result, "/data.ts");
        assertTrue(data.contains("defaultExpandAll: true"));
        assertTrue(data.contains("checkStrictly: true"));
        assertFalse(data.contains("treeDefaultExpandAll"));
    }

    @ParameterizedTest
    @EnumSource(value = CodegenFrontTypeEnum.class, names = {
            "VUE3_VBEN5_ANTD_SCHEMA", "VUE3_VBEN5_ANTD_GENERAL",
            "VUE3_VBEN5_ANTDV_NEXT_SCHEMA", "VUE3_VBEN5_ANTDV_NEXT_GENERAL",
            "VUE3_VBEN5_EP_SCHEMA", "VUE3_VBEN5_EP_GENERAL"})
    public void testExecute_importRemovalClearsPayload(CodegenFrontTypeEnum frontType) {
        // 準備引數
        codegenProperties.setImportEnable(true);
        codegenEngine.initGlobalBindingMap();
        CodegenTableDO table = getTable("student").setFrontType(frontType.getType())
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"), null, null);
        // 斷言：移除可視檔案時也清空提交來源
        String form = findFile(result, "/import-form.vue");
        assertTrue(form.contains(":on-remove=\"handleRemove\""));
        assertTrue(form.contains("formApi.setFieldValue('file', undefined)") || form.contains("fileRef.value = null"));
        if (frontType == CodegenFrontTypeEnum.VUE3_VBEN5_EP_SCHEMA
                || frontType == CodegenFrontTypeEnum.VUE3_VBEN5_EP_GENERAL) {
            assertTrue(form.contains(":on-exceed=\"handleExceed\""));
        }
    }

    @ParameterizedTest
    @EnumSource(value = CodegenFrontTypeEnum.class, names = {
            "VUE3_VBEN5_ANTD_SCHEMA", "VUE3_VBEN5_ANTD_GENERAL",
            "VUE3_VBEN5_ANTDV_NEXT_SCHEMA", "VUE3_VBEN5_ANTDV_NEXT_GENERAL",
            "VUE3_VBEN5_EP_SCHEMA", "VUE3_VBEN5_EP_GENERAL"})
    public void testExecute_masterChildEditing(CodegenFrontTypeEnum frontType) {
        // 準備引數：一對多聯絡人和一對一班主任
        CodegenTableDO table = getTable("student").setFrontType(frontType.getType())
                .setTemplateType(CodegenTemplateTypeEnum.MASTER_NORMAL.getType());
        CodegenTableDO contact = getTable("contact").setFrontType(frontType.getType())
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType()).setSubJoinColumnId(100L).setSubJoinMany(true);
        CodegenTableDO teacher = getTable("teacher").setFrontType(frontType.getType())
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType()).setSubJoinColumnId(200L).setSubJoinMany(false);
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"),
                List.of(contact, teacher), List.of(getColumnList("contact"), getColumnList("teacher")));
        // 斷言：新增和刪除以目前表格為準，不重複追加，新增臨時編號不提交
        String form = findFile(result, "/student-contact-form.vue");
        assertTrue(form.contains("getTableData()"));
        assertTrue(form.contains("inserted.has(row) ? { ...row, id: undefined } : { ...row }"));
        assertFalse(form.contains("getRemoveRecords()"));
        assertFalse(form.contains(".concat(insertRecords"));
        assertFalse(form.contains("$dictType"));
        assertTrue(form.contains("getStudentContactListByStudentId"));
        if (frontType.name().endsWith("SCHEMA")) {
            assertTrue(form.contains("<template #actions="));
        }
        result.forEach((path, content) -> {
            if (path.endsWith(".vue") || path.endsWith("data.ts")) {
                assertFalse(content.contains("#/api/infra/student"), path + "：API 匯入必須匹配生成目錄");
                assertFalse(content.contains("VxeTableGridOptions<StudentApi.StudentContact>") && content.contains("import type { InfraStudentApi }"),
                        path + "：子表名稱空間應與匯入一致");
            }
        });
        if (frontType == CodegenFrontTypeEnum.VUE3_VBEN5_ANTDV_NEXT_GENERAL) {
            assertTrue(form.matches("(?s).*import\\s*\\{[^}]*\\bmessage\\b[^}]*}\\s*from 'antdv-next'.*"),
                    "子表驗證提示必須匯入實際的訊息元件");
        }
        if (frontType == CodegenFrontTypeEnum.VUE3_VBEN5_EP_GENERAL) {
            assertTrue(form.contains(":icon=\"Plus\""));
            assertFalse(form.contains("h(Plus)"), "圖示使用匯入的元件，避免未繫結的 h");
        }
        assertTrue(form.contains("function validate(): boolean"));
        assertTrue(form.contains("=== undefined"));
        assertTrue(form.contains("loadData([])") || form.contains("list.value = []"));
        String parentForm = findFile(result, "/modules/form.vue");
        assertTrue(parentForm.contains("studentContactFormRef.value?.validate()"));
        assertFalse(parentForm.contains("TODO 列表值驗證"));
    }

    @ParameterizedTest
    @EnumSource(value = CodegenTemplateTypeEnum.class, names = { "MASTER_ERP", "MASTER_INNER" })
    public void testExecute_eleChildListImports(CodegenTemplateTypeEnum templateType) {
        // 準備引數
        CodegenFrontTypeEnum frontType = CodegenFrontTypeEnum.VUE3_VBEN5_EP_GENERAL;
        CodegenTableDO table = getTable("student").setFrontType(frontType.getType())
                .setTemplateType(templateType.getType());
        CodegenTableDO contact = getTable("contact").setFrontType(frontType.getType())
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType()).setSubJoinColumnId(100L).setSubJoinMany(true);
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"),
                List.of(contact), List.of(getColumnList("contact")));
        // 斷言：ERP 子表查詢實際呼叫的工具必須匯入
        String index = findFile(result, "/index.vue");
        assertTrue(index.contains("<VbenVxeTableToolbar"));
        assertTrue(index.contains("</VbenVxeTableToolbar>"));
        assertFalse(index.contains("<TableToolbar"));
        String list = findFile(result, "/student-contact-list.vue");
        if (templateType == CodegenTemplateTypeEnum.MASTER_ERP) {
            assertTrue(list.contains("<VbenVxeTableToolbar"));
            assertTrue(list.contains("</VbenVxeTableToolbar>"));
            assertFalse(list.contains("</TableToolbar>"));
            assertTrue(list.contains("getStudentContactPage({"));
            assertTrue(list.contains("...queryParams,"));
            assertTrue(list.contains("studentId: props.studentId"));
            assertFalse(list.contains("cloneDeep"));
        }
        assertTrue(list.contains("formatDateTime(row."));
        assertTrue(list.matches("(?s).*import\\s*\\{[^}]*\\bformatDateTime\\b[^}]*}\\s*from '@vben/utils'.*"));
    }

    @Test
    public void testExecute_vue3ImportUploadResponse() {
        // 準備引數
        codegenProperties.setImportEnable(true);
        codegenEngine.initGlobalBindingMap();
        CodegenTableDO table = getTable("student").setFrontType(CodegenFrontTypeEnum.VUE3_ELEMENT_PLUS.getType())
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"), null, null);
        // 斷言
        String form = findFile(result, "/StudentImportForm.vue");
        assertTrue(form.contains("const res = await StudentApi.importStudent(formData)"));
        assertTrue(form.contains("const data = res.data"));
    }


    @Test
    public void testExecute_vben2DateRangeFormat() {
        // 準備引數
        CodegenTableDO table = getTable("student").setFrontType(CodegenFrontTypeEnum.VUE3_VBEN2_ANTD_SCHEMA.getType())
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"), null, null);
        // 斷言：查詢區間提交後端需要的時間字串
        String data = findFile(result, ".data.ts");
        assertTrue(data.contains("valueFormat: 'YYYY-MM-DD HH:mm:ss'"));
        assertTrue(data.contains("allowClear: true"));
    }

    @Test
    public void testExecute_uniappPaginationContract() {
        // 準備引數
        CodegenTableDO table = getTable("student").setFrontType(CodegenFrontTypeEnum.VUE3_ADMIN_UNIAPP_WOT.getType())
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, getColumnList("student"), null, null);
        // 斷言：移動端已有分頁/失敗恢復契約保持有效，避免機械套用 PC 元件寫法
        String api = findFile(result, "/index.ts");
        assertTrue(api.contains("params: PageParam"));
        assertFalse(api.contains("PageReqVO"));
        String list = result.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith("/index.vue") && entry.getValue().contains("<z-paging"))
                .findFirst().orElseThrow().getValue();
        assertTrue(list.contains("completeByTotal(data.list, data.total)"));
        assertTrue(list.contains("complete(false)"));
        assertTrue(list.contains("uni.$off("));
    }

    private static String findFile(Map<String, String> result, String suffix) {
        return result.entrySet().stream().filter(entry -> entry.getKey().endsWith(suffix))
                .findFirst().orElseThrow(() -> new AssertionError("缺少生成檔案：" + suffix)).getValue();
    }
}
