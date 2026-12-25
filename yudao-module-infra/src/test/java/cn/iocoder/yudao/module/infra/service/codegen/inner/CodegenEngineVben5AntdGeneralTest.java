package cn.iocoder.yudao.module.infra.service.codegen.inner;

import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenFrontTypeEnum;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenTemplateTypeEnum;
import com.baomidou.mybatisplus.annotation.DbType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * {@link CodegenEngine} 的 Vue3 + Vben5 + AntD + General 單元測試
 *
 * @author 芋道原始碼
 */
public class CodegenEngineVben5AntdGeneralTest extends CodegenEngineAbstractTest {

    private static final Integer FRONT_TYPE = CodegenFrontTypeEnum.VUE3_VBEN5_ANTD_GENERAL.getType();

    @Test
    public void testExecute_one() {
        // 準備引數
        CodegenTableDO table = getTable("student")
                .setFrontType(FRONT_TYPE)
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        List<CodegenColumnDO> columns = getColumnList("student");

        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, columns, null, null);
        // 斷言
        assertResult(result, "/vben5_antd_general_one");
    }

    @Test
    public void testExecute_one_importEnable() {
        // 開啟 import 開關
        codegenProperties.setImportEnable(true);
        codegenEngine.initGlobalBindingMap();
        // 準備引數
        CodegenTableDO table = getTable("student")
                .setFrontType(FRONT_TYPE)
                .setTemplateType(CodegenTemplateTypeEnum.ONE.getType());
        List<CodegenColumnDO> columns = getColumnList("student");

        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, columns, null, null);
        // 斷言
        assertResult(result, "/vben5_antd_general_one_importEnable");
    }

    @Test
    public void testExecute_tree() {
        // 準備引數
        CodegenTableDO table = getTable("category")
                .setFrontType(FRONT_TYPE)
                .setTemplateType(CodegenTemplateTypeEnum.TREE.getType());
        List<CodegenColumnDO> columns = getColumnList("category");

        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, columns, null, null);
        // 斷言
        assertResult(result, "/vben5_antd_general_tree");
    }

    @Test
    public void testExecute_master_normal() {
        testExecute_master(CodegenTemplateTypeEnum.MASTER_NORMAL, "/vben5_antd_general_master_normal");
    }

    @Test
    public void testExecute_master_erp() {
        testExecute_master(CodegenTemplateTypeEnum.MASTER_ERP, "/vben5_antd_general_master_erp");
    }

    @Test
    public void testExecute_master_inner() {
        testExecute_master(CodegenTemplateTypeEnum.MASTER_INNER, "/vben5_antd_general_master_inner");
    }

    private void testExecute_master(CodegenTemplateTypeEnum templateType, String path) {
        // 準備引數
        CodegenTableDO table = getTable("student")
                .setFrontType(FRONT_TYPE)
                .setTemplateType(templateType.getType());
        List<CodegenColumnDO> columns = getColumnList("student");
        // 準備引數（子表）
        CodegenTableDO contactTable = getTable("contact")
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType())
                .setFrontType(FRONT_TYPE)
                .setSubJoinColumnId(100L).setSubJoinMany(true);
        List<CodegenColumnDO> contactColumns = getColumnList("contact");
        // 準備引數（班主任）
        CodegenTableDO teacherTable = getTable("teacher")
                .setTemplateType(CodegenTemplateTypeEnum.SUB.getType())
                .setFrontType(FRONT_TYPE)
                .setSubJoinColumnId(200L).setSubJoinMany(false);
        List<CodegenColumnDO> teacherColumns = getColumnList("teacher");

        // 呼叫
        Map<String, String> result = codegenEngine.execute(DbType.MYSQL, table, columns,
                Arrays.asList(contactTable, teacherTable), Arrays.asList(contactColumns, teacherColumns));
        // 斷言
        assertResult(result, path);
    }

}
