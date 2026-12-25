package cn.iocoder.yudao.module.infra.framework.file.core.utils;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.http.HttpUtils;
import com.google.common.annotations.VisibleForTesting;
import jakarta.servlet.http.HttpServletResponse;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.io.LookaheadInputStream;
import org.apache.tika.mime.MimeTypeException;
import org.apache.tika.mime.MimeTypes;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 檔案型別 Utils
 *
 * @author 芋道原始碼
 */
@Slf4j
public class FileTypeUtils {

    private static final Tika TIKA = new Tika();

    /**
     * 透過檔案流探測型別時，最多讀取的檔案頭部位元組數
     *
     * 目的：探測只緩衝有限的頭部，避免大檔案整體讀入記憶體
     */
    private static final int DETECT_LIMIT = 256 * 1024;

    /**
     * 獲得檔案的 mineType，對於 doc，jar 等檔案會有誤差
     *
     * @param data 檔案內容
     * @return mineType 無法識別時會返回“application/octet-stream”
     */
    public static String getMineType(byte[] data) {
        return detectContent(data, null);
    }

    /**
     * 已知檔名，取得檔案型別，在某些情況下比透過位元組陣列準確，例如使用 jar 檔案時，透過名字更為準確
     *
     * @param name 檔名
     * @return mineType 無法識別時會返回“application/octet-stream”
     */
    public static String getMineType(String name) {
        return detectByName(name);
    }

    /**
     * 在擁有檔案和資料的情況下，最好使用此方法，最為準確
     *
     * @param data 檔案內容
     * @param name 檔名
     * @return mineType 無法識別時會返回“application/octet-stream”
     */
    public static String getMineType(byte[] data, String name) {
        return detectContent(data, name);
    }

    /**
     * 透過檔案流和檔名獲得 mineType，只讀取檔案頭部，讀取後重設到原位置，不會吞掉已讀取的內容
     *
     * @param data 檔案流，必須支援 mark / reset
     * @param name 檔名
     * @return mineType 無法識別時會返回“application/octet-stream”
     */
    @SneakyThrows
    public static String getMineType(InputStream data, String name) {
        Assert.isTrue(data.markSupported(), "檔案流必須支援 mark / reset");
        // 關閉 LookaheadInputStream 時，會將 data 重設到讀取前的位置
        // 注意：讀取、重設失敗時直接丟擲，不能按檔名兜底，否則後續輸出的內容會缺失頭部
        byte[] head;
        try (InputStream lookahead = new LookaheadInputStream(data, DETECT_LIMIT)) {
            head = lookahead.readNBytes(DETECT_LIMIT);
        }
        return detectContent(head, name);
    }

    private static String detectContent(byte[] data, String name) {
        return detectContent(TIKA, data, name);
    }

    /**
     * 按內容和檔名識別，失敗時只按檔名識別
     *
     * 例如說：Tika 4 的 Detector 介面與 classpath 上舊的 {@code org.gagravarr.tika.OggDetector} 不相容，
     * 識別時丟擲 AbstractMethodError（LinkageError），會把正常的檔案上傳、下載打成 500
     */
    @VisibleForTesting
    static String detectContent(Tika tika, byte[] data, String name) {
        try {
            return name == null ? tika.detect(data) : tika.detect(data, name);
        } catch (Exception | LinkageError ex) {
            log.warn("[detectContent][按內容識別檔案({})型別失敗，改為按檔名識別]", name, ex);
            return detectByName(name);
        }
    }

    /**
     * 只按副檔名識別，不能呼叫 {@link Tika#detect(String)}：該方法同樣會呼叫全部 SPI Detector
     */
    private static String detectByName(String name) {
        if (StrUtil.isBlank(name)) {
            return MimeTypes.OCTET_STREAM;
        }
        return MimeTypes.getDefaultMimeTypes().getMimeType(name).getName();
    }

    /**
     * 根據 mineType 獲得檔案字尾
     *
     * 注意：如果取得不到，或者發生異常，都返回 null
     *
     * @param mineType 型別
     * @return 字尾，例如說 .pdf
     */
    public static String getExtension(String mineType) {
        try {
            return MimeTypes.getDefaultMimeTypes().forName(mineType).getExtension();
        } catch (MimeTypeException e) {
            log.warn("[getExtension][取得檔案字尾({}) 失敗]", mineType, e);
            return null;
        }
    }

    /**
     * 返回附件
     *
     * @param response 響應
     * @param filename 檔名
     * @param content  附件內容
     */
    public static void writeAttachment(HttpServletResponse response, String filename, byte[] content) throws IOException {
        // 設定 header 和 contentType
        String mineType = getMineType(content, filename);
        // 檔名可能偽裝，按內容識別為 SVG、HTML、XML 等可攜帶指令碼的型別時，以內容為準
        String contentMineType = getMineType(content);
        if (!isScriptable(mineType) && isScriptable(contentMineType)) {
            mineType = contentMineType;
        }
        response.setContentType(mineType);
        response.setHeader("X-Content-Type-Options", "nosniff");
        // 設定內容顯示、下載檔名：https://www.cnblogs.com/wq-9/articles/12165056.html
        if (isImage(mineType) && !isScriptable(mineType)) {
            // 參見 https://github.com/YunaiV/ruoyi-vue-pro/issues/692 討論
            response.setHeader("Content-Disposition", buildContentDisposition("inline", filename));
        } else {
            // SVG 等可攜帶指令碼的檔案：直接開啟時按附件下載；保留原型別，頁面中作為圖片引用時仍可顯示
            response.setHeader("Content-Disposition", buildContentDisposition("attachment", filename));
            // 被 object、embed 等嵌入時，按沙箱執行，禁止指令碼、隔離來源
            if (isScriptable(mineType)) {
                response.setHeader("Content-Security-Policy", "sandbox");
            }
        }
        // 針對 video 的特殊處理，解決影片地址在移動端播放的相容性問題
        if (StrUtil.containsIgnoreCase(mineType, "video")) {
            response.setHeader("Accept-Ranges", "bytes");
            response.setHeader("Content-Length", String.valueOf(content.length));
        }
        // 輸出附件
        IoUtil.write(response.getOutputStream(), false, content);
    }

    /**
     * 返回附件，邊讀邊寫，不把整個檔案讀入記憶體
     *
     * 注意：流式輸出不設定 Content-Length 和 Accept-Ranges：真實長度未知時不能憑空宣告，且不支援 Range 分段請求，
     * 帶 Range 的請求仍返回完整內容
     *
     * @param response 響應
     * @param filename 檔名
     * @param content  附件內容，由呼叫方關閉
     */
    public static void writeAttachment(HttpServletResponse response, String filename, InputStream content) throws IOException {
        // 設定 header 和 contentType：按檔案頭部和檔名探測型別
        InputStream input = content.markSupported() ? content : new BufferedInputStream(content);
        String mineType = getMineType(input, filename);
        // 檔名可能偽裝，按內容識別為 SVG、HTML、XML 等可攜帶指令碼的型別時，以內容為準
        String contentMineType = getMineType(input, null);
        if (!isScriptable(mineType) && isScriptable(contentMineType)) {
            mineType = contentMineType;
        }
        response.setContentType(mineType);
        response.setHeader("X-Content-Type-Options", "nosniff");
        // 設定內容顯示、下載檔名：普通圖片 inline，其它 attachment
        if (isImage(mineType) && !isScriptable(mineType)) {
            response.setHeader("Content-Disposition", buildContentDisposition("inline", filename));
        } else {
            // SVG 等可攜帶指令碼的檔案：直接開啟時按附件下載；保留原型別，頁面中作為圖片引用時仍可顯示
            response.setHeader("Content-Disposition", buildContentDisposition("attachment", filename));
            // 被 object、embed 等嵌入時，按沙箱執行，禁止指令碼、隔離來源
            if (isScriptable(mineType)) {
                response.setHeader("Content-Security-Policy", "sandbox");
            }
        }
        // 輸出附件
        IoUtil.copy(input, response.getOutputStream());
    }

    /**
     * 拼接 Content-Disposition 響應頭
     *
     * filename* 攜帶 UTF-8 編碼的完整檔名，供支援 RFC 5987 的瀏覽器使用。
     * filename 攜帶 ASCII 兜底檔名，相容不識別 filename* 的舊客戶端。
     *
     * @param dispositionType inline 或 attachment
     * @param filename        原始檔名
     * @return 響應頭的值
     */
    private static String buildContentDisposition(String dispositionType, String filename) {
        return StrUtil.format("{};filename=\"{}\";filename*=UTF-8''{}",
                dispositionType, buildFallbackFilename(filename), HttpUtils.encodeUrlPathSegment(filename));
    }

    /**
     * 構建 filename 引數使用的 ASCII 兜底檔名
     *
     * 檔名放在雙引號裡，所以雙引號和反斜槓要轉義，否則會截斷或破壞響應頭。
     * 控制字元和非 ASCII 字元替換為 _，避免響應頭注入和舊客戶端亂碼。
     * 檔名為空時使用 download。
     *
     * @param filename 原始檔名
     * @return 只含可見 ASCII 字元的檔名
     */
    private static String buildFallbackFilename(String filename) {
        if (StrUtil.isEmpty(filename)) {
            return "download";
        }
        StringBuilder result = new StringBuilder(filename.length());
        for (int i = 0; i < filename.length(); i++) {
            char ch = filename.charAt(i);
            if (ch == '"' || ch == '\\') {
                result.append('\\').append(ch);
            } else if (ch >= 0x20 && ch <= 0x7E) {
                result.append(ch);
            } else {
                result.append('_');
            }
        }
        return result.toString();
    }

    /**
     * 判斷是否是圖片
     *
     * @param mineType 型別
     * @return 是否是圖片
     */
    public static boolean isImage(String mineType) {
        return StrUtil.startWith(mineType, "image/");
    }

    /**
     * 判斷是否是可攜帶指令碼的型別，例如說 SVG、HTML、XHTML、XML，同源直接開啟時會執行其中的指令碼
     *
     * 注意：Office 的 openxmlformats 型別以 document、sheet 等結尾，不屬於此類
     *
     * @param mineType 型別
     * @return 是否可攜帶指令碼
     */
    public static boolean isScriptable(String mineType) {
        return StrUtil.containsAnyIgnoreCase(mineType, "svg", "html") || StrUtil.endWithIgnoreCase(mineType, "xml");
    }

}
