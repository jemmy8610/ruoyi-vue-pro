package cn.iocoder.yudao.module.report.framework.ajreport.core.util;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardZipUtils.ZipContent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DASHBOARD_IMPORT_FILE_INVALID;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjDashboardZipUtils} 的單元測試類：解包限制、路徑穿越、檔案型別
 *
 * @author 芋道原始碼
 */
public class AjDashboardZipUtilsTest extends BaseMockitoUnitTest {

    @TempDir
    Path tmpDir;

    private ZipContent unzip(Map<String, byte[]> entries) {
        return AjDashboardZipUtils.unzip(new ByteArrayInputStream(zip(entries)), tmpDir);
    }

    @Test
    public void testUnzip_sourceLayout() throws Exception {
        // 準備引數：原始碼佈局的壓縮包（頂層目錄 + dashboard.json、圖片、dataset.json）
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("a1b2c3d4/dashboard.json", utf8("{}"));
        entries.put("a1b2c3d4/image/11111111-1111-1111-1111-111111111111.png", PNG);
        entries.put("a1b2c3d4/dataset.json", utf8("[]"));

        // 呼叫
        ZipContent content = unzip(entries);

        // 斷言：dashboard、dataset 內容正確，圖片按 UUID 檔名（去掉副檔名）索引
        assertEquals("{}", new String(content.dashboardJson()));
        assertEquals("[]", new String(content.dataSetJson()));
        assertEquals(1, content.images().size());
        Path image = content.images().get("11111111-1111-1111-1111-111111111111");
        assertArrayEquals(PNG, Files.readAllBytes(image));
    }

    @Test
    public void testUnzip_withoutTopDirectory() {
        // 準備引數：沒有頂層目錄，圖片副檔名為大寫
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("dashboard.json", utf8("{}"));
        entries.put("image/x.PNG", PNG);

        // 呼叫
        ZipContent content = unzip(entries);

        // 斷言：能識別 dashboard.json，沒有 dataset，圖片按檔名（去掉副檔名）索引
        assertNotNull(content.dashboardJson());
        assertNull(content.dataSetJson());
        assertTrue(content.images().containsKey("x"));
    }

    @Test
    public void testUnzip_directoryEntriesAndMacosxIgnored() {
        // 準備引數：含目錄條目，以及 __MACOSX、.DS_Store 垃圾檔案
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/", new byte[0]);
        entries.put("top/image/", new byte[0]);
        entries.put("top/dashboard.json", utf8("{}"));
        entries.put("__MACOSX/top/._dashboard.json", utf8("junk"));
        entries.put("top/.DS_Store", utf8("junk"));

        // 呼叫
        ZipContent content = unzip(entries);

        // 斷言：垃圾檔案與目錄條目被忽略，只剩 dashboard.json
        assertNotNull(content.dashboardJson());
        assertTrue(content.images().isEmpty());
    }

    @Test
    public void testUnzip_tooManyEntries() {
        // 準備引數：1 個 dashboard.json 加 MAX_ENTRIES 張圖片，條目總數超限
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8("{}"));
        for (int i = 0; i < AjDashboardZipUtils.MAX_ENTRIES; i++) { // 加上第一個，共 501 個
            entries.put("top/image/img" + i + ".png", PNG);
        }
        // 呼叫，並斷言異常
        assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED, "條目數超過 500");
    }

    @Test
    public void testUnzip_exactlyMaxEntries_ok() {
        // 準備引數：條目總數恰好等於 MAX_ENTRIES
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8("{}"));
        for (int i = 0; i < AjDashboardZipUtils.MAX_ENTRIES - 1; i++) {
            entries.put("top/image/img" + i + ".png", PNG);
        }
        // 呼叫，並斷言：未超限，圖片數為 MAX_ENTRIES - 1
        assertEquals(AjDashboardZipUtils.MAX_ENTRIES - 1, unzip(entries).images().size());
    }

    @Test
    public void testUnzip_entryTooLarge() {
        // 準備引數：單個圖片條目解壓後超過單條上限
        byte[] big = new byte[(int) AjDashboardZipUtils.MAX_ENTRY_BYTES + 1]; // 全 0，壓縮後很小，解壓超限
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8("{}"));
        entries.put("top/image/big.png", big);
        // 呼叫，並斷言異常
        assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED,
                "條目 top/image/big.png 解壓後超過 20 MB");
    }

    @Test
    public void testUnzip_entryAtLimit_ok() {
        // 準備引數：單個圖片條目解壓後恰好等於單條上限
        byte[] atLimit = new byte[(int) AjDashboardZipUtils.MAX_ENTRY_BYTES];
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/image/limit.png", atLimit);
        // 呼叫，並斷言：解壓成功，識別到 1 張圖片
        assertEquals(1, unzip(entries).images().size());
    }

    @Test
    public void testUnzip_totalTooLarge() {
        // 6 個 19 MB 的圖片，單個都不超限，總量 114 MB 超過 100 MB
        byte[] each = new byte[19 * 1024 * 1024];
        Map<String, byte[]> entries = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) {
            entries.put("top/image/img" + i + ".png", each);
        }
        // 呼叫，並斷言異常
        assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED, "總解壓大小超過 100 MB");
    }

    @Test
    public void testUnzip_directoryEntryBytesCounted() {
        // 準備引數：5 個 19 MB 的圖片（95 MB，未超限），另有一個帶內容的目錄條目 19 MB，合計超過 100 MB
        byte[] each = new byte[19 * 1024 * 1024];
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/", each);
        for (int i = 0; i < 5; i++) {
            entries.put("top/image/img" + i + ".png", each);
        }
        // 呼叫，並斷言異常：目錄條目的解包位元組同樣計入總量
        assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED, "總解壓大小超過 100 MB");

        // 呼叫，並斷言異常：目錄條目同樣受單條上限約束
        Map<String, byte[]> single = new LinkedHashMap<>();
        single.put("top/image/", new byte[(int) AjDashboardZipUtils.MAX_ENTRY_BYTES + 1]);
        assertServiceException(() -> unzip(single), AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED,
                "條目 top/image/ 解壓後超過 20 MB");

        // 呼叫，並斷言：去掉目錄條目裡的內容後同一個包照常匯入
        entries.put("top/", new byte[0]);
        assertEquals(5, unzip(entries).images().size());
    }

    @Test
    public void testUnzip_pathTraversalAndAbsolutePath() {
        // 準備引數：路徑穿越、絕對路徑、反斜槓、磁碟機代號等非法條目名，逐個構造只含該條目的壓縮包
        for (String name : new String[]{"../evil.json", "top/../../evil.png", "top/image/../../x.png", "/etc/dashboard.json",
                "\\windows\\dashboard.json", "C:/dashboard.json", "top\\dashboard.json", "top/image/a..png"}) {
            Map<String, byte[]> entries = new LinkedHashMap<>();
            entries.put(name, utf8("{}"));
            // 呼叫，並斷言異常：條目名不合法
            assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_FILE_INVALID,
                    "條目名不合法：" + name);
        }
    }

    @Test
    public void testUnzip_unexpectedFileTypes() {
        // 準備引數：指令碼、SVG、可執行檔案、多級目錄等不支援的條目，逐個構造只含該條目的壓縮包
        for (String name : new String[]{"top/run.sh", "top/image/a.svg", "top/image/a.exe", "top/image/a.png.exe",
                "top/image/sub/a.png", "top/other.json", "a/b/c/dashboard.json", "top/image/a b.png"}) {
            Map<String, byte[]> entries = new LinkedHashMap<>();
            entries.put(name, utf8("{}"));
            // 呼叫，並斷言異常：不支援的檔案
            assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_FILE_INVALID, "不支援的檔案：" + name);
        }
    }

    @Test
    public void testUnzip_duplicateDashboardJson() {
        // 準備引數：兩個不同目錄下各有一個 dashboard.json
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("a/dashboard.json", utf8("{}"));
        entries.put("b/dashboard.json", utf8("{}"));
        // 呼叫，並斷言異常
        assertServiceException(() -> unzip(entries), AJ_DASHBOARD_IMPORT_FILE_INVALID, "重複的 dashboard.json");
    }

    @Test
    public void testUnzip_notZipOrCorrupted() {
        // 不是 ZIP：讀不到任何條目，由上層以「缺少 dashboard.json」拒絕
        ZipContent content = AjDashboardZipUtils.unzip(new ByteArrayInputStream(utf8("not a zip")), tmpDir);
        assertNull(content.dashboardJson());
        // 損壞的 ZIP：壓縮資料被截斷
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top/dashboard.json", utf8("{\"k\":\"" + StrUtil.repeat("0123456789abcdef", 4096) + "\"}"));
        byte[] zip = zip(entries);
        byte[] truncated = java.util.Arrays.copyOf(zip, zip.length / 2);
        // 呼叫，並斷言異常
        assertServiceException(() -> AjDashboardZipUtils.unzip(new ByteArrayInputStream(truncated), tmpDir),
                AJ_DASHBOARD_IMPORT_FILE_INVALID, "不是有效的 ZIP 檔案");
    }

    @Test
    public void testDetectImageExt() {
        // 呼叫，並斷言：按檔案頭識別 PNG、JPEG、GIF、WebP
        assertEquals("png", AjDashboardZipUtils.detectImageExt(PNG));
        assertEquals("jpg", AjDashboardZipUtils.detectImageExt(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0}));
        assertEquals("gif", AjDashboardZipUtils.detectImageExt(utf8("GIF89a000000")));
        assertEquals("webp", AjDashboardZipUtils.detectImageExt(utf8("RIFF0000WEBP")));
        // 呼叫，並斷言：SVG、內容過短、null 均不識別，返回 null
        assertNull(AjDashboardZipUtils.detectImageExt(utf8("<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>")));
        assertNull(AjDashboardZipUtils.detectImageExt(utf8("short")));
        assertNull(AjDashboardZipUtils.detectImageExt(null));
    }

    /**
     * 最小的合法 PNG 檔案頭（識別格式只看檔案頭）
     */
    private static final byte[] PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0, 1, 2, 3};

    /**
     * @param entries 條目名 -> 內容，按迭代順序寫入；條目名以 / 結尾為目錄條目，內容非空時同樣寫入
     */
    private static byte[] zip(Map<String, byte[]> entries) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out.toByteArray();
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

}
