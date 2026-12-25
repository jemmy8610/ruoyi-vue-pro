package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.io.IoUtil;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.fontbox.ttf.CmapLookup;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.io.Closeable;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 已嵌入 PDF 文件的中文字型（子集嵌入），連同需要保持開啟直到文件儲存的字型資源
 *
 * @author 芋道原始碼
 */
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public final class AjPdfFont implements Closeable {

    /**
     * 已嵌入文件的字型，繪製文字時使用
     */
    @Getter
    private final PDType0Font font;
    /**
     * Unicode 到字形的對映，判斷字型裡有沒有某個字元
     */
    private final CmapLookup cmap;
    /**
     * 字型檔案等資源，文件儲存後才能關閉
     */
    private final List<Closeable> resources;
    /**
     * 字型來源描述：檔案路徑與字型名
     */
    @Getter
    private final String description;
    /**
     * 字元寬度快取：碼點 -> 字號為 1 時的寬度
     */
    private final Map<Integer, Float> widthCache = new HashMap<>();

    public boolean hasGlyph(int codePoint) {
        return cmap.getGlyphId(codePoint) > 0;
    }

    /**
     * @return 字號為 1 時某個字元的寬度
     */
    public float width(int codePoint) {
        return widthCache.computeIfAbsent(codePoint, cp -> {
            try {
                return font.getStringWidth(new String(Character.toChars(cp))) / 1000f;
            } catch (IOException | RuntimeException ex) {
                return 0.5f;
            }
        });
    }

    @Override
    public void close() {
        resources.forEach(IoUtil::close);
    }

}
