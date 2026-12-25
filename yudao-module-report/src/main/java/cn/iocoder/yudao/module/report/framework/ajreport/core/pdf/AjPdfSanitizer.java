package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;

import java.io.IOException;
import java.util.*;

/**
 * 去掉 PDF 裡的活動內容，只留下列印用的靜態頁面：匯入的底圖、匯出時疊加前的底圖都先經過這裡
 *
 * 去掉：
 * 1. 文件的開啟動作（OpenAction 為動作時；為目標頁時保留）、文件與頁面的附加動作（AA）
 * 2. 名稱樹裡的 JavaScript、嵌入附件（EmbeddedFiles）、多媒體（Renditions、AlternatePresentations）；
 *    文件、頁面、頁面資源裡圖形物件的關聯檔案（AF），PDF 包（Collection）
 * 3. 書籤（Outlines）：跳轉本文件的 GoTo 動作改為目標（Dest），其餘動作去掉；書籤本身保留
 * 4. 表單：XFA 去掉；表單域先拍平成靜態內容（保留外觀），拍平失敗時連同控制元件註解一起去掉（提示填寫的內容不再顯示）
 * 5. 註解：連結、表單控制元件、多媒體、附件、3D 註解去掉；其餘註解（批註、圖章等）保留外觀，去掉其上的動作；
 *    其中沒有外觀的（如部分便箋）提示匯出時不顯示，見 {@link AjPdfWriter}
 * 6. 加密：只有許可權密碼時去掉加密（呼叫方負責載入，有開啟密碼的載入不了）
 *
 * @author 芋道原始碼
 */
@Slf4j
public final class AjPdfSanitizer {

    /**
     * 整個去掉的註解型別：會觸發跳轉、指令碼、播放、開啟附件，或是表單控制元件
     */
    private static final Set<String> REMOVED_ANNOTATION_SUBTYPES = new HashSet<>(Arrays.asList(
            "Link", "Widget", "Screen", "Movie", "Sound", "RichMedia", "FileAttachment", "3D"));
    /**
     * 名稱樹裡的多媒體：Renditions（媒體播放）、AlternatePresentations（幻燈片，可帶指令碼）
     */
    private static final List<COSName> MULTIMEDIA_NAME_TREES = Arrays.asList(
            COSName.getPDFName("Renditions"), COSName.getPDFName("AlternatePresentations"));
    /**
     * 關聯檔案（PDF 2.0）、PDF 包
     */
    private static final COSName AF = COSName.getPDFName("AF");
    private static final COSName COLLECTION = COSName.getPDFName("Collection");
    private static final COSName GO_TO = COSName.getPDFName("GoTo");

    private AjPdfSanitizer() {
    }

    /**
     * 去掉或改動的一類內容
     */
    @Data
    @AllArgsConstructor
    public static class Warning {

        /**
         * 型別，見 contract：DECRYPTED、REMOVED_JAVASCRIPT 等
         */
        private String code;
        /**
         * 說明
         */
        private String message;
        /**
         * 個數
         */
        private Integer count;

    }

    /**
     * 原地去掉活動內容
     *
     * @param document 已載入的 PDF
     * @return 去掉、改動的內容，按型別合併；沒有時為空列表
     */
    public static List<Warning> sanitize(PDDocument document) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        // 1. 加密：只有許可權密碼時能載入，儲存時去掉加密
        if (document.isEncrypted()) {
            document.setAllSecurityToBeRemoved(true);
            increment(counts, "DECRYPTED", 1);
        }
        // 2. 文件級：開啟動作、附加動作、名稱樹裡的指令碼與附件
        PDDocumentCatalog catalog = document.getDocumentCatalog();
        COSDictionary catalogDict = catalog.getCOSObject();
        if (catalogDict.getDictionaryObject(COSName.OPEN_ACTION) instanceof COSDictionary) {
            catalogDict.removeItem(COSName.OPEN_ACTION);
            increment(counts, "REMOVED_OPEN_ACTION", 1);
        }
        if (catalogDict.containsKey(COSName.AA)) {
            catalogDict.removeItem(COSName.AA);
            increment(counts, "REMOVED_ADDITIONAL_ACTIONS", 1);
        }
        COSBase names = catalogDict.getDictionaryObject(COSName.NAMES);
        if (names instanceof COSDictionary) {
            if (((COSDictionary) names).containsKey(COSName.JAVA_SCRIPT)) {
                ((COSDictionary) names).removeItem(COSName.JAVA_SCRIPT);
                increment(counts, "REMOVED_JAVASCRIPT", 1);
            }
            if (((COSDictionary) names).containsKey(COSName.EMBEDDED_FILES)) {
                ((COSDictionary) names).removeItem(COSName.EMBEDDED_FILES);
                increment(counts, "REMOVED_EMBEDDED_FILES", 1);
            }
            for (COSName key : MULTIMEDIA_NAME_TREES) {
                if (((COSDictionary) names).containsKey(key)) {
                    ((COSDictionary) names).removeItem(key);
                    increment(counts, "REMOVED_MULTIMEDIA", 1);
                }
            }
        }
        removeAssociatedFiles(catalogDict, counts);
        if (catalogDict.containsKey(COLLECTION)) {
            catalogDict.removeItem(COLLECTION);
            increment(counts, "REMOVED_EMBEDDED_FILES", 1);
        }
        // 3. 書籤：只留跳轉本文件的目標
        sanitizeOutlines(catalogDict, counts);
        // 4. 表單：去掉 XFA，表單域拍平成靜態內容
        sanitizeForm(catalog, counts);
        // 5. 頁面：附加動作、關聯檔案、註解
        for (PDPage page : document.getPages()) {
            if (page.getCOSObject().containsKey(COSName.AA)) {
                page.getCOSObject().removeItem(COSName.AA);
                increment(counts, "REMOVED_ADDITIONAL_ACTIONS", 1);
            }
            removeAssociatedFiles(page.getCOSObject(), counts);
            removeXObjectAssociatedFiles(page, counts);
            sanitizeAnnotations(page, counts);
        }
        // 6. 轉成提示
        List<Warning> warnings = new ArrayList<>();
        counts.forEach((code, count) -> warnings.add(new Warning(code, message(code, count), count)));
        return warnings;
    }

    private static void sanitizeForm(PDDocumentCatalog catalog, Map<String, Integer> counts) {
        if (!(catalog.getCOSObject().getDictionaryObject(COSName.ACRO_FORM) instanceof COSDictionary)) {
            return;
        }
        // 用預設修復讀取：需要外觀（NeedAppearances）的域先生成外觀，拍平後才看得見
        PDAcroForm acroForm;
        try {
            acroForm = catalog.getAcroForm();
        } catch (RuntimeException ex) {
            log.warn("[sanitizeForm][表單讀取失敗，去掉表單]", ex);
            acroForm = null;
        }
        if (acroForm == null) {
            // 讀不了表單：控制元件註解在註解環節整個去掉，填寫的內容不再顯示
            catalog.getCOSObject().removeItem(COSName.ACRO_FORM);
            increment(counts, "REMOVED_FORM", 1);
            return;
        }
        if (acroForm.hasXFA()) {
            acroForm.setXFA(null);
            increment(counts, "REMOVED_XFA", 1);
        }
        int fieldCount = acroForm.getFields().size();
        if (fieldCount > 0) {
            try {
                acroForm.flatten();
                increment(counts, "FLATTENED_FORM", fieldCount);
            } catch (IOException | RuntimeException ex) {
                // 拍平失敗：沒拍平的控制元件註解在註解環節整個去掉，填寫的內容不再顯示
                log.warn("[sanitizeForm][表單域拍平失敗，去掉表單控制元件]", ex);
                increment(counts, "REMOVED_FORM", fieldCount);
            }
        }
        catalog.getCOSObject().removeItem(COSName.ACRO_FORM);
    }

    /**
     * 去掉關聯檔案（AF）：值為檔案規格的陣列，檔案內容隨 PDF 儲存
     */
    private static void removeAssociatedFiles(COSDictionary dict, Map<String, Integer> counts) {
        if (dict != null && dict.containsKey(AF)) {
            dict.removeItem(AF);
            increment(counts, "REMOVED_EMBEDDED_FILES", 1);
        }
    }

    /**
     * 去掉頁面資源裡圖形物件（圖片、表單 XObject）的關聯檔案；只看頁面直接引用的一層
     */
    private static void removeXObjectAssociatedFiles(PDPage page, Map<String, Integer> counts) {
        COSBase resources = page.getCOSObject().getDictionaryObject(COSName.RESOURCES);
        COSBase xObjects = resources instanceof COSDictionary ? ((COSDictionary) resources).getDictionaryObject(COSName.XOBJECT) : null;
        if (!(xObjects instanceof COSDictionary)) {
            return;
        }
        for (COSName name : ((COSDictionary) xObjects).keySet()) {
            COSBase xObject = ((COSDictionary) xObjects).getDictionaryObject(name);
            if (xObject instanceof COSDictionary) {
                removeAssociatedFiles((COSDictionary) xObject, counts);
            }
        }
    }

    /**
     * 書籤：逐項（含子書籤，防環）把跳轉本文件的 GoTo 動作改為目標，其餘動作（指令碼、外鏈、開啟檔案等）去掉
     */
    private static void sanitizeOutlines(COSDictionary catalogDict, Map<String, Integer> counts) {
        COSBase outlines = catalogDict.getDictionaryObject(COSName.OUTLINES);
        if (!(outlines instanceof COSDictionary)) {
            return;
        }
        Set<COSDictionary> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<COSDictionary> pending = new ArrayDeque<>();
        pushOutline(pending, ((COSDictionary) outlines).getDictionaryObject(COSName.FIRST));
        while (!pending.isEmpty()) {
            COSDictionary item = pending.pop();
            if (!visited.add(item)) {
                continue;
            }
            COSBase action = item.getDictionaryObject(COSName.A);
            if (action != null) {
                COSBase destination = action instanceof COSDictionary
                        && GO_TO.equals(((COSDictionary) action).getCOSName(COSName.S))
                        ? ((COSDictionary) action).getDictionaryObject(COSName.D) : null;
                if (destination != null && !item.containsKey(COSName.DEST)) {
                    item.setItem(COSName.DEST, destination);
                } else if (destination == null) {
                    increment(counts, "REMOVED_OUTLINE_ACTIONS", 1);
                }
                item.removeItem(COSName.A);
            }
            pushOutline(pending, item.getDictionaryObject(COSName.FIRST));
            pushOutline(pending, item.getDictionaryObject(COSName.NEXT));
        }
    }

    private static void pushOutline(Deque<COSDictionary> pending, COSBase item) {
        if (item instanceof COSDictionary) {
            pending.push((COSDictionary) item);
        }
    }

    private static void sanitizeAnnotations(PDPage page, Map<String, Integer> counts) {
        List<PDAnnotation> annotations;
        try {
            annotations = page.getAnnotations();
        } catch (IOException ex) {
            // 註解讀不了：整個去掉，不保留無法檢查的內容
            page.getCOSObject().removeItem(COSName.ANNOTS);
            increment(counts, "REMOVED_ANNOTATIONS", 1);
            return;
        }
        if (annotations.isEmpty()) {
            return;
        }
        List<PDAnnotation> kept = new ArrayList<>();
        for (PDAnnotation annotation : annotations) {
            if (REMOVED_ANNOTATION_SUBTYPES.contains(annotation.getSubtype())) {
                increment(counts, "REMOVED_ANNOTATIONS", 1);
                continue;
            }
            COSDictionary dict = annotation.getCOSObject();
            if (dict.containsKey(COSName.A) || dict.containsKey(COSName.AA)) {
                dict.removeItem(COSName.A);
                dict.removeItem(COSName.AA);
                increment(counts, "REMOVED_ANNOTATION_ACTIONS", 1);
            }
            removeAssociatedFiles(dict, counts);
            if (AjPdfWriter.isVisibleAnnotation(annotation) && annotation.getNormalAppearanceStream() == null) {
                increment(counts, "ANNOTATIONS_WITHOUT_APPEARANCE", 1);
            }
            kept.add(annotation);
        }
        if (kept.isEmpty()) {
            // 全部去掉：PDFBox 3 的 setAnnotations 不接受 null
            page.getCOSObject().removeItem(COSName.ANNOTS);
        } else if (kept.size() != annotations.size()) {
            page.setAnnotations(kept);
        }
    }

    private static void increment(Map<String, Integer> counts, String code, int count) {
        counts.merge(code, count, Integer::sum);
    }

    private static String message(String code, int count) {
        switch (code) {
            case "DECRYPTED":
                return "去掉了 PDF 的許可權密碼（加密）";
            case "REMOVED_OPEN_ACTION":
                return "去掉了開啟文件時執行的動作";
            case "REMOVED_ADDITIONAL_ACTIONS":
                return "去掉了 " + count + " 處文件、頁面的附加動作";
            case "REMOVED_JAVASCRIPT":
                return "去掉了文件裡的 JavaScript 指令碼";
            case "REMOVED_EMBEDDED_FILES":
                return "去掉了文件裡的嵌入附件";
            case "REMOVED_XFA":
                return "去掉了 XFA 動態表單";
            case "REMOVED_MULTIMEDIA":
                return "去掉了文件裡的多媒體播放內容";
            case "REMOVED_OUTLINE_ACTIONS":
                return "去掉了 " + count + " 個書籤上的動作（指令碼、外部連結等），書籤保留";
            case "FLATTENED_FORM":
                return "把 " + count + " 個表單域拍平成靜態內容，不能再填寫";
            case "REMOVED_FORM":
                return "表單拍平失敗，去掉了表單（" + count + " 個表單域），其中填寫的內容不再顯示";
            case "ANNOTATIONS_WITHOUT_APPEARANCE":
                return "有 " + count + " 個註解（如便箋）沒有外觀，匯出的 PDF 裡不顯示";
            case "REMOVED_ANNOTATIONS":
                return "去掉了 " + count + " 個連結、表單控制元件、多媒體或附件註解";
            case "REMOVED_ANNOTATION_ACTIONS":
                return "去掉了 " + count + " 個註解上的動作，註解外觀保留";
            default:
                return code;
        }
    }

}
