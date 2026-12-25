package cn.iocoder.yudao.module.infra.service.codegen.inner;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.ZipUtil;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenColumnDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.codegen.CodegenTableDO;
import cn.iocoder.yudao.module.infra.enums.codegen.CodegenVOTypeEnum;
import cn.iocoder.yudao.module.infra.framework.codegen.config.CodegenProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Spy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * {@link CodegenEngine} 的單元測試抽象基類
 *
 * @author 芋道原始碼
 */
public abstract class CodegenEngineAbstractTest extends BaseMockitoUnitTest {

    /**
     * 測試檔案資源目錄
     */
    private String resourcesPath = "";

    @InjectMocks
    protected CodegenEngine codegenEngine;

    @Spy
    protected CodegenProperties codegenProperties = new CodegenProperties()
            .setBasePackage("cn.iocoder.yudao")
            .setVoType(CodegenVOTypeEnum.VO.getType())
            .setDeleteBatchEnable(true)
            .setUnitTestEnable(true)
            .setImportEnable(false);

    @BeforeEach
    public void setUp() {
        codegenEngine.setJakartaEnable(true); // 強制使用 jakarta，保證單測可以基於 jakarta 斷言
        codegenEngine.initGlobalBindingMap();
        // 取得測試檔案 resources 路徑，writeResult 除錯用
        String absolutePath = FileUtil.getAbsolutePath("application-unit-test.yaml");
        resourcesPath = absolutePath.split("/target")[0] + "/src/test/resources/codegen/";
    }

    protected static CodegenTableDO getTable(String name) {
        String content = ResourceUtil.readUtf8Str("codegen/table/" + name + ".json");
        return JsonUtils.parseObject(content, "table", CodegenTableDO.class);
    }

    protected static List<CodegenColumnDO> getColumnList(String name) {
        String content = ResourceUtil.readUtf8Str("codegen/table/" + name + ".json");
        List<CodegenColumnDO> list = JsonUtils.parseArray(content, "columns", CodegenColumnDO.class);
        list.forEach(column -> {
            if (column.getNullable() == null) {
                column.setNullable(false);
            }
            if (column.getCreateOperation() == null) {
                column.setCreateOperation(false);
            }
            if (column.getUpdateOperation() == null) {
                column.setUpdateOperation(false);
            }
            if (column.getListOperation() == null) {
                column.setListOperation(false);
            }
            if (column.getListOperationResult() == null) {
                column.setListOperationResult(false);
            }
            if (column.getDictType() == null) {
                column.setDictType(""); // 與 infra_codegen_column 表 dict_type 欄位的預設值一致
            }
        });
        return list;
    }

    /**
     * 重新生成斷言資料的開關，命令列加 {@code -Dcodegen.regenerate=true} 啟用
     */
    private static final boolean REGENERATE = Boolean.parseBoolean(System.getProperty("codegen.regenerate", "false"));

    @SuppressWarnings("rawtypes")
    protected void assertResult(Map<String, String> result, String path) {
        if (REGENERATE) {
            writeResult(result, resourcesPath + path);
            return;
        }
        String assertContent = ResourceUtil.readUtf8Str("codegen/" + path + "/assert.json");
        List<HashMap> asserts = JsonUtils.parseArray(assertContent, HashMap.class);
        Set<String> expectedFiles = asserts.stream()
                .map(m -> (String) m.get("filePath"))
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        assertEquals(expectedFiles, result.keySet(), "生成檔案集合不匹配");
        // 驗證每個檔案；歸一化 \r\n 為 \n，讓斷言不依賴檔案落盤的換行風格
        asserts.forEach(assertMap -> {
            String contentPath = (String) assertMap.get("contentPath");
            String filePath = (String) assertMap.get("filePath");
            String expected = normalizeLineEndings(ResourceUtil.readUtf8Str("codegen/" + path + "/" + contentPath));
            String actual = result.get(filePath);
            assertEquals(expected, normalizeLineEndings(actual), filePath + "：不匹配");
        });
    }

    /**
     * 統一換行符並忽略檔案末尾換行，避免 Windows/Unix 落盤差異導致快照斷言失敗
     */
    private static String normalizeLineEndings(String content) {
        if (content == null) {
            return null;
        }
        content = content.replace("\r\n", "\n").replace('\r', '\n');
        // 從尾部掃描一次末尾換行，只 substring 一次，避免正則回溯
        int end = content.length();
        while (end > 0 && content.charAt(end - 1) == '\n') {
            end--;
        }
        return content.substring(0, end);
    }

    // ==================== normalizeLineEndings 單測 ====================

    @Test
    void testNormalizeLineEndings_nullAndEmpty() {
        assertNull(normalizeLineEndings(null));
        assertEquals("", normalizeLineEndings(""));
    }

    @Test
    void testNormalizeLineEndings_crlf() {
        assertEquals("a\nb", normalizeLineEndings("a\r\nb\r\n\r\n"));
        assertEquals("a\nb", normalizeLineEndings("a\rb\r"));
        assertEquals("a\n\nb", normalizeLineEndings("a\r\n\rb\n\r\n"));
    }

    @Test
    void testNormalizeLineEndings_innerNewlinesKept() {
        // 連續換行後還有正文，只去掉末尾的換行
        assertEquals("a\n\n\nb", normalizeLineEndings("a\n\n\nb\n\n"));
        assertEquals("\n\na", normalizeLineEndings("\n\na\n"));
    }

    @Test
    void testNormalizeLineEndings_onlyNewlines() {
        assertEquals("", normalizeLineEndings("\n"));
        assertEquals("", normalizeLineEndings("\n\r\n\r"));
    }

    @Test
    void testNormalizeLineEndings_noTrailingNewline() {
        assertEquals("abc", normalizeLineEndings("abc"));
        assertEquals("a\nb", normalizeLineEndings("a\nb"));
    }

    @Test
    void testNormalizeLineEndings_blankKept() {
        // 只去掉換行，其它空白保持原樣
        assertEquals("  \t", normalizeLineEndings("  \t"));
        assertEquals("a  ", normalizeLineEndings("a  \n\n"));
        assertEquals("a\n  ", normalizeLineEndings("a\n  "));
    }

    @Test
    void testNormalizeLineEndings_longInput() {
        String inner = "\n".repeat(200_000);
        String content = "x" + inner + "y" + "\r\n".repeat(200_000);
        String result = assertTimeoutPreemptively(Duration.ofSeconds(5), () -> normalizeLineEndings(content));
        assertEquals("x" + inner + "y", result);

        String onlyNewlines = "\r\n".repeat(500_000);
        assertEquals("", assertTimeoutPreemptively(Duration.ofSeconds(5), () -> normalizeLineEndings(onlyNewlines)));
    }

    // ==================== 除錯專用 ====================

    /**
     * 【除錯使用】將生成的程式碼，寫入到檔案
     *
     * @param result 生成的程式碼
     * @param path   寫入檔案的路徑
     */
    protected void writeFile(Map<String, String> result, String path) {
        // 生成壓縮包
        String[] paths = result.keySet().toArray(new String[0]);
        ByteArrayInputStream[] ins = result.values().stream().map(IoUtil::toUtf8Stream).toArray(ByteArrayInputStream[]::new);
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        ZipUtil.zip(outputStream, paths, ins);
        // 寫入檔案
        FileUtil.writeBytes(outputStream.toByteArray(), path);
    }

    /**
     * 【除錯使用】將生成的結果，寫入到檔案
     *
     * @param result   生成的程式碼
     * @param basePath 寫入檔案的路徑（絕對路徑）
     */
    protected void writeResult(Map<String, String> result, String basePath) {
        // 寫入檔案內容
        List<Map<String, String>> asserts = new ArrayList<>();
        Set<String> usedContentPaths = new LinkedHashSet<>();
        result.forEach((filePath, fileContent) -> {
            String lastFilePath = StrUtil.subAfter(filePath, '/', true);
            String ext = StrUtil.subAfter(lastFilePath, '.', true);
            String name = StrUtil.subBefore(lastFilePath, '.', true);
            String parentPath = StrUtil.subBefore(filePath, '/' + lastFilePath, true);
            String parentDir = StrUtil.subAfter(parentPath, '/', true);
            // index.vue 按頁面語義穩定歸檔，避免結果迭代順序導致列表頁和表單頁的快照路徑互換
            String contentPath = "index".equals(name) && ObjectUtils.equalsAny(parentDir, "form", "detail")
                    ? ext + '/' + parentDir + '/' + name : ext + '/' + name;
            // ERP 多個子表的 form/index.vue 仍可能撞名，繼續補充祖父目錄區分
            if (usedContentPaths.contains(contentPath)) {
                String grandParentDir = StrUtil.subAfter(StrUtil.subBefore(parentPath, '/' + parentDir, true), '/', true);
                contentPath = ext + '/' + grandParentDir + '/' + parentDir + '/' + name;
                for (int i = 2; usedContentPaths.contains(contentPath); i++) {
                    contentPath = ext + '/' + grandParentDir + '/' + parentDir + '/' + name + '-' + i;
                }
            }
            usedContentPaths.add(contentPath);
            asserts.add(MapUtil.<String, String>builder().put("filePath", filePath)
                    .put("contentPath", contentPath).build());
            FileUtil.writeUtf8String(fileContent, basePath + "/" + contentPath);
        });
        // 寫入 assert.json 檔案
        FileUtil.writeUtf8String(JsonUtils.toJsonPrettyString(asserts), basePath + "/assert.json");
    }

}
