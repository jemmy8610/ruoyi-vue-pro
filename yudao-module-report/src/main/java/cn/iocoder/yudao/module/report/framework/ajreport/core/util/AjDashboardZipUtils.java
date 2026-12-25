package cn.iocoder.yudao.module.report.framework.ajreport.core.util;

import cn.hutool.core.io.NullOutputStream;
import cn.hutool.core.util.StrUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DASHBOARD_IMPORT_FILE_INVALID;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED;

// TODO @AI：挪到 core/util 包？DONE：已從 core/dashboard 挪到 core/util，同 AjDashboardImageUtils；core/dashboard 只剩這兩個工具類，隨之去掉
/**
 * 大屏匯入匯出 ZIP 的工具類：安全解包、圖片型別識別
 *
 * ZIP 結構同 AJ-Report：{@code <頂層目錄>/dashboard.json}、{@code <頂層目錄>/image/<圖片編號>.<副檔名>}；
 * 另外本專案在 {@code <頂層目錄>/dataset.json} 裡附帶資料集定義（可選，源匯入時會忽略）。頂層目錄可有可無
 *
 * @author 芋道原始碼
 */
public final class AjDashboardZipUtils {

    /**
     * ZIP 裡的大屏設計檔名
     */
    public static final String DASHBOARD_JSON = "dashboard.json";
    /**
     * ZIP 裡的資料集定義檔名
     */
    public static final String DATASET_JSON = "dataset.json";
    /**
     * ZIP 裡的圖片目錄名
     */
    public static final String IMAGE_DIR = "image";

    /**
     * 條目數上限
     */
    public static final int MAX_ENTRIES = 500;
    /**
     * 單個條目解壓後的大小上限：20 MB
     */
    public static final long MAX_ENTRY_BYTES = 20L * 1024 * 1024;
    /**
     * 總解壓大小上限：100 MB
     */
    public static final long MAX_TOTAL_BYTES = 100L * 1024 * 1024;

    /**
     * 圖片條目的檔名：編號 + 圖片副檔名
     */
    private static final Pattern IMAGE_FILE_NAME = Pattern.compile(
            "^[A-Za-z0-9_\\-]{1,100}\\.(png|jpg|jpeg|gif|bmp|webp)$", Pattern.CASE_INSENSITIVE);
    /**
     * Windows 磁碟機代號開頭的路徑，解包時拒絕
     */
    private static final Pattern WINDOWS_DRIVE = Pattern.compile("^[A-Za-z]:.*");

    private AjDashboardZipUtils() {
    }

    /**
     * 解包結果；不用 record，保持 JDK 8 可編譯，訪問方法名同 record
     */
    public static final class ZipContent {

        /**
         * dashboard.json 的內容
         */
        private final byte[] dashboardJson;
        /**
         * dataset.json 的內容，沒有則為 null
         */
        private final byte[] dataSetJson;
        /**
         * 圖片：圖片編號（檔名去掉副檔名）-> 臨時檔案；圖片內容已落在解包用的臨時目錄
         */
        private final Map<String, Path> images;

        ZipContent(byte[] dashboardJson, byte[] dataSetJson, Map<String, Path> images) {
            this.dashboardJson = dashboardJson;
            this.dataSetJson = dataSetJson;
            this.images = images;
        }

        public byte[] dashboardJson() {
            return dashboardJson;
        }

        public byte[] dataSetJson() {
            return dataSetJson;
        }

        public Map<String, Path> images() {
            return images;
        }

    }

    /**
     * 安全解包：只讀取預期的條目，不按條目名落盤（圖片落到呼叫方給的臨時目錄下自己生成的檔名）
     *
     * 限制：條目數 ≤ 500、單個條目解壓後 ≤ 20 MB、總解壓 ≤ 100 MB（所有條目，含目錄條目、忽略項）；拒絕絕對路徑和含 .. 的條目名；
     * 只接受 dashboard.json、dataset.json 和 image 目錄下的 png、jpg、jpeg、gif、bmp、webp
     *
     * @param in     ZIP 內容
     * @param tmpDir 存放圖片的臨時目錄，由呼叫方建立和刪除
     */
    public static ZipContent unzip(InputStream in, Path tmpDir) {
        byte[] dashboardJson = null;
        byte[] dataSetJson = null;
        Map<String, Path> images = new LinkedHashMap<>();
        long total = 0;
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++count > MAX_ENTRIES) {
                    throw exception(AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED, "條目數超過 " + MAX_ENTRIES);
                }
                String name = entry.getName();
                validateEntryName(name);
                // 目錄條目不保留；正常沒有內容，帶了內容時同忽略項讀完丟棄，位元組同樣計入單條、總量上限（上游跟進 UP-24）
                if (entry.isDirectory()) {
                    total = copyLimited(zip, NullOutputStream.NULL_OUTPUT_STREAM, total, name);
                    continue;
                }
                Kind kind = classify(name);
                // 無論是否保留，都邊讀邊計數，避免壓縮炸彈
                if (kind.type == Type.DASHBOARD || kind.type == Type.DATASET) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    total = copyLimited(zip, out, total, name);
                    if (kind.type == Type.DASHBOARD) {
                        if (dashboardJson != null) {
                            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "重複的 " + DASHBOARD_JSON);
                        }
                        dashboardJson = out.toByteArray();
                    } else {
                        if (dataSetJson != null) {
                            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "重複的 " + DATASET_JSON);
                        }
                        dataSetJson = out.toByteArray();
                    }
                } else if (kind.type == Type.IMAGE) {
                    if (images.containsKey(kind.imageKey)) {
                        throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "重複的圖片 " + StrUtil.maxLength(name, 100));
                    }
                    Path file = tmpDir.resolve("img-" + images.size());
                    try (OutputStream out = Files.newOutputStream(file)) {
                        total = copyLimited(zip, out, total, name);
                    }
                    images.put(kind.imageKey, file);
                } else { // 忽略項（如 __MACOSX、.DS_Store）：讀完丟棄
                    total = copyLimited(zip, NullOutputStream.NULL_OUTPUT_STREAM, total, name);
                }
            }
        } catch (IOException ex) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "不是有效的 ZIP 檔案");
        }
        return new ZipContent(dashboardJson, dataSetJson, images);
    }

    private static long copyLimited(InputStream in, OutputStream out, long total, String name) throws IOException {
        byte[] buffer = new byte[8192];
        long entryBytes = 0;
        int len;
        while ((len = in.read(buffer)) > 0) {
            entryBytes += len;
            total += len;
            if (entryBytes > MAX_ENTRY_BYTES) {
                throw exception(AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED,
                        "條目 " + StrUtil.maxLength(name, 100) + " 解壓後超過 " + (MAX_ENTRY_BYTES >> 20) + " MB");
            }
            if (total > MAX_TOTAL_BYTES) {
                throw exception(AJ_DASHBOARD_IMPORT_LIMIT_EXCEEDED, "總解壓大小超過 " + (MAX_TOTAL_BYTES >> 20) + " MB");
            }
            out.write(buffer, 0, len);
        }
        return total;
    }

    /**
     * 拒絕絕對路徑、磁碟機代號、含 .. 或反斜槓、含控制字元的條目名
     */
    static void validateEntryName(String name) {
        boolean invalid = StrUtil.isEmpty(name) || name.length() > 255
                || name.startsWith("/") || name.startsWith("\\") || WINDOWS_DRIVE.matcher(name).matches()
                || name.contains("..") || name.contains("\\")
                || name.chars().anyMatch(c -> c < 0x20 || c == 0x7f);
        if (invalid) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID,
                    "條目名不合法：" + StrUtil.maxLength(StrUtil.nullToEmpty(name).replaceAll("[\\p{Cntrl}]", "?"), 100));
        }
    }

    private enum Type {DASHBOARD, DATASET, IMAGE, IGNORE}

    private static final class Kind {

        /**
         * 條目型別
         */
        private final Type type;
        /**
         * 圖片編號，僅圖片條目有值
         */
        private final String imageKey;

        private Kind(Type type, String imageKey) {
            this.type = type;
            this.imageKey = imageKey;
        }

        private Type type() {
            return type;
        }

        private String imageKey() {
            return imageKey;
        }

    }

    /**
     * 條目分類：[頂層目錄/]dashboard.json、[頂層目錄/]dataset.json、[頂層目錄/]image/檔案；其餘拒絕（除 macOS 的附帶檔案）
     */
    private static Kind classify(String name) {
        String[] segments = name.split("/");
        String file = segments[segments.length - 1];
        if (segments[0].equals("__MACOSX") || file.equals(".DS_Store")) {
            return new Kind(Type.IGNORE, null);
        }
        if (segments.length <= 2 && file.equals(DASHBOARD_JSON)) {
            return new Kind(Type.DASHBOARD, null);
        }
        if (segments.length <= 2 && file.equals(DATASET_JSON)) {
            return new Kind(Type.DATASET, null);
        }
        boolean inImageDir = (segments.length == 2 && segments[0].equals(IMAGE_DIR))
                || (segments.length == 3 && segments[1].equals(IMAGE_DIR));
        if (inImageDir && IMAGE_FILE_NAME.matcher(file).matches()) {
            return new Kind(Type.IMAGE, file.substring(0, file.indexOf('.')));
        }
        throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID,
                "不支援的檔案：" + StrUtil.maxLength(name, 100));
    }

    /**
     * 按檔案頭識別圖片格式
     *
     * @return 副檔名（png、jpg、gif、bmp、webp）；不是支援的圖片返回 null
     */
    public static String detectImageExt(byte[] content) {
        if (content == null || content.length < 12) {
            return null;
        }
        if ((content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N' && content[3] == 'G') {
            return "png";
        }
        if ((content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (content[0] == 'G' && content[1] == 'I' && content[2] == 'F' && content[3] == '8') {
            return "gif";
        }
        if (content[0] == 'B' && content[1] == 'M') {
            return "bmp";
        }
        if (content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P') {
            return "webp";
        }
        return null;
    }

}
