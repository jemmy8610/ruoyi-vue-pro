package cn.iocoder.yudao.module.report.framework.ajreport.core.excel;

import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.StrUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.fontbox.ttf.CmapLookup;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeCollection;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_PDF_FONT_INVALID;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_EXCEL_PDF_FONT_NOT_FOUND;

/**
 * 為 PDF 文件載入中文字型並子集嵌入
 *
 * 1. 配置了 pdf-font-path 且檔案存在：只用它，不能用（不是字型、沒有中文字形、不允許嵌入）拋 AJ_EXCEL_PDF_FONT_INVALID
 * 2. 沒有配置，或配置的檔案不存在：用 {@link AjPdfSystemFontFinder} 探測的候選字型，依次嘗試，第一個可用的勝出
 * 3. 都不可用拋 AJ_EXCEL_PDF_FONT_NOT_FOUND
 *
 * .ttc 字型集合取其中第一個含中文字形的字型（TrueTypeCollection）；只支援 TrueType 輪廓（有 glyf 表）的字型，
 * CFF 輪廓的 .otf 不支援子集嵌入，會被跳過
 *
 * @author 芋道原始碼
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjPdfFontLoader {

    /**
     * 探測字型是否含中文字形用的字：“中”
     */
    private static final int PROBE_CODE_POINT = 0x4E2D;

    /**
     * 載入中文字型：優先用配置的字型檔案，其次依次嘗試系統字型，規則見類註解
     *
     * @param document       PDF 文件，字型嵌入到其中
     * @param configuredPath 配置的字型檔案路徑，可為空
     * @param finder         系統字型探測
     * @return 字型；呼叫方在文件儲存之後關閉
     */
    public static AjPdfFont load(PDDocument document, String configuredPath, AjPdfSystemFontFinder finder) {
        // 1. 配置了字型且檔案存在：只用它，不能用直接報錯，不再回退到系統字型
        if (StrUtil.isNotBlank(configuredPath)) {
            File file = new File(configuredPath.trim());
            if (file.isFile()) {
                try {
                    return loadFile(document, file);
                } catch (IOException | RuntimeException ex) {
                    throw exception(AJ_EXCEL_PDF_FONT_INVALID, file.getPath() + "（" + ex.getMessage() + "）");
                }
            }
            log.warn("[load][配置的 PDF 字型檔案({}) 不存在，改用系統字型]", configuredPath);
        }
        // 2. 依次嘗試系統字型，第一個可用的勝出
        List<File> candidates = finder == null ? new ArrayList<>() : finder.find();
        for (File candidate : candidates) {
            try {
                return loadFile(document, candidate);
            } catch (IOException | RuntimeException ex) {
                log.debug("[load][系統字型({}) 不可用：{}]", candidate, ex.getMessage());
            }
        }
        // 3. 都不可用
        throw exception(AJ_EXCEL_PDF_FONT_NOT_FOUND);
    }

    /**
     * 從字型檔案載入一個含中文字形、TrueType 輪廓的字型，子集嵌入到文件
     *
     * @param document PDF 文件
     * @param file     .ttf 或 .ttc 字型檔案
     * @return 字型；失敗時已關閉開啟的字型資源
     * @throws IOException 不是字型、沒有中文字形、是 CFF 輪廓等不可用的情況
     */
    private static AjPdfFont loadFile(PDDocument document, File file) throws IOException {
        List<Closeable> resources = new ArrayList<>();
        try {
            // 1.1 .ttc 字型集合：取其中第一個 TrueType 輪廓且含中文字形的字型
            TrueTypeFont chosen = null;
            if (file.getName().toLowerCase().endsWith(".ttc")) {
                TrueTypeCollection collection = new TrueTypeCollection(file);
                resources.add(collection);
                List<TrueTypeFont> fonts = new ArrayList<>();
                collection.processAllFonts(fonts::add);
                for (TrueTypeFont font : fonts) {
                    if (isTrueTypeOutline(font) && hasChinese(font)) {
                        chosen = font;
                        break;
                    }
                }
            } else {
                // 1.2 單個字型檔案：CFF 輪廓直接拒絕，給出明確原因
                TrueTypeFont font = new TTFParser().parse(new RandomAccessReadBufferedFile(file));
                resources.add(font);
                if (!isTrueTypeOutline(font)) {
                    throw new IOException("不支援 CFF 輪廓的 OpenType 字型（如 .otf 的 Noto Sans CJK），請改用 TrueType 輪廓的 .ttf、.ttc");
                }
                if (hasChinese(font)) {
                    chosen = font;
                }
            }
            if (chosen == null) {
                throw new IOException("字型沒有中文字形，或是不支援的 CFF 輪廓 OpenType 字型（.ttc 裡的字型需為 TrueType 輪廓）");
            }
            // 2. 子集嵌入：只嵌入文件裡用到的字形
            PDType0Font pdFont = PDType0Font.load(document, chosen, true);
            CmapLookup cmap = chosen.getUnicodeCmapLookup(false);
            return new AjPdfFont(pdFont, cmap, resources, file.getPath() + " / " + chosen.getName());
        } catch (IOException | RuntimeException ex) {
            // 載入失敗：關閉已開啟的字型資源，再拋給呼叫方嘗試下一個候選
            resources.forEach(IoUtil::close);
            throw ex;
        }
    }

    /**
     * PDFBox 的子集嵌入只支援 TrueType 輪廓（有 glyf 表）；CFF 輪廓的 OpenType 字型（如 .otf 的 Noto Sans CJK、冬青黑體）
     * 只能整體嵌入，體積過大，不使用
     */
    private static boolean isTrueTypeOutline(TrueTypeFont font) {
        return font.getTableMap().containsKey("glyf");
    }

    private static boolean hasChinese(TrueTypeFont font) throws IOException {
        CmapLookup cmap = font.getUnicodeCmapLookup(false);
        return cmap != null && cmap.getGlyphId(PROBE_CODE_POINT) > 0;
    }

}
