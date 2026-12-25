package cn.iocoder.yudao.module.report.framework.ajreport.core.pdf;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 匿名分享由瀏覽器生成 PDF 時下發的公開快照：從填好資料的快照（{@link AjPdfSnapshotFiller} 的結果）按渲染白名單重新組裝，
 * 只帶實際參與繪製的頁面、元素、樣式、表格列與單元格、圖片資源，其餘一律不帶（附件、圖層、後設資料、原生文字、名稱、繫結欄位、
 * 設計時的元素編號、表格列的欄位名、隱藏元素、驗證與計算表示式、連結、內嵌字型等），同服務端公開輸出不給匿名訪問者底圖原檔案：
 * 1. 底圖：由呼叫方按公開輸出另生成只有底圖、底圖頁為圖片的 PDF 傳入（見 {@link #baseOnly(JSONObject)}），與 pageOrder 逐頁對應，
 *    引用底圖的頁面改為引用同序號的頁
 * 2. 元素：只認瀏覽器生成範圍內的型別（文字、圖片、表格、矩形等圖形、直線、橢圓）的繪製欄位；其他型別只留編號、型別、位置，
 *    由瀏覽器端的驗證按「不在範圍內」報錯，不會悄悄畫出或漏掉
 * 3. 欄位值按渲染時的型別複製：簡單欄位只認字串、數值、布林中對應的一種（物件、陣列不帶），物件欄位只複製已定義的鍵，
 *    陣列欄位逐項按同樣規則複製
 * 4. 表格：資料行只留可見列數以內的單元格，單元格只留字串、數值、布林（其他為空串）；單元格樣式只留可見列內的；
 *    文字：固定按字面輸出（textFormat 為 plain，同服務端），不按 inline-markdown 生成連結
 * 5. 圖片：只留內嵌的 PNG、JPEG（data:image/png、data:image/jpeg 的 base64 data URI）與它引用的同樣格式的圖片資源；
 *    外部地址、其他格式不下發，瀏覽器端按沒有圖片報錯
 *
 * 快照裡有公開快照表達不了、但會影響輸出的寫法（{@link #isSupported(JSONObject)} 為 false）時，呼叫方報錯
 *
 * @author 芋道原始碼
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AjPdfPublicSnapshot {

    /**
     * 會影響輸出、公開快照不帶的後設資料：同前端 univerPdfs.ts 的 UNSUPPORTED_METADATA
     */
    private static final List<String> UNSUPPORTED_METADATA = Arrays.asList(
            "watermarkText", "excludeBasePdfOnExport", "startPageNumber", "bookmarks", "batesConfig", "nativeTextSpansByPage");

    /**
     * 欄位值的型別：只複製型別相符的值
     */
    private enum Kind {
        STRING, NUMBER, BOOLEAN,
        /** 字串、數值、布林之一 */
        SCALAR,
        NUMBER_LIST, STRING_LIST
    }

    /**
     * 物件陣列的型別：每項按 spec 複製，不是物件的項不帶
     */
    private static final class ListOf {

        /**
         * 每項的欄位定義，同 {@link #spec(Object...)}
         */
        private final Map<String, Object> spec;

        private ListOf(Map<String, Object> spec) {
            this.spec = spec;
        }

    }

    private static final Map<String, Object> PAGE_SIZE = spec("width", Kind.NUMBER, "height", Kind.NUMBER, "preset", Kind.STRING);
    private static final Map<String, Object> CROP_BOX = spec("left", Kind.NUMBER, "top", Kind.NUMBER,
            "width", Kind.NUMBER, "height", Kind.NUMBER);
    private static final Map<String, Object> DOCUMENT = spec("pageSize", PAGE_SIZE, "margins", Kind.NUMBER_LIST);
    private static final Map<String, Object> PAGE = spec("id", Kind.STRING, "pageSize", PAGE_SIZE,
            "backgroundColor", Kind.STRING, "rotation", Kind.NUMBER, "cropBox", CROP_BOX);
    private static final Map<String, Object> TRANSFORM = spec("left", Kind.NUMBER, "top", Kind.NUMBER, "width", Kind.NUMBER,
            "height", Kind.NUMBER, "angle", Kind.NUMBER, "flipX", Kind.BOOLEAN, "flipY", Kind.BOOLEAN);
    private static final Map<String, Object> BORDER_WIDTHS = spec("top", Kind.NUMBER, "right", Kind.NUMBER,
            "bottom", Kind.NUMBER, "left", Kind.NUMBER);
    private static final Map<String, Object> STYLE = spec("fontFamily", Kind.STRING, "fontSize", Kind.NUMBER,
            "fontWeight", Kind.STRING, "italic", Kind.BOOLEAN, "underline", Kind.BOOLEAN, "strikethrough", Kind.BOOLEAN,
            "characterSpacing", Kind.NUMBER, "color", Kind.STRING, "backgroundColor", Kind.STRING, "borderColor", Kind.STRING,
            "borderWidth", Kind.NUMBER, "borderRadius", Kind.NUMBER, "textAlign", Kind.STRING, "verticalAlign", Kind.STRING,
            "lineHeight", Kind.NUMBER, "padding", Kind.NUMBER, "borderStyle", Kind.STRING, "borderWidths", BORDER_WIDTHS);
    private static final Map<String, Object> RICH_SPAN = spec("text", Kind.STRING, "bold", Kind.BOOLEAN, "italic", Kind.BOOLEAN,
            "color", Kind.STRING, "fontSize", Kind.NUMBER, "underline", Kind.BOOLEAN, "strikethrough", Kind.BOOLEAN,
            "code", Kind.BOOLEAN, "backgroundColor", Kind.STRING);
    private static final Map<String, Object> COLUMN = spec("header", Kind.STRING, "widthRatio", Kind.NUMBER,
            "align", Kind.STRING, "verticalAlign", Kind.STRING, "format", Kind.STRING, "decimals", Kind.NUMBER,
            "currencySymbol", Kind.STRING, "autoFitFontSize", Kind.BOOLEAN, "minFontSize", Kind.NUMBER);
    private static final Map<String, Object> MERGE = spec("row", Kind.NUMBER, "col", Kind.NUMBER,
            "rowSpan", Kind.NUMBER, "colSpan", Kind.NUMBER);
    /**
     * 所有元素共有的繪製欄位（編號另行生成）
     */
    private static final Map<String, Object> ELEMENT = spec("type", Kind.STRING, "transform", TRANSFORM,
            "opacity", Kind.NUMBER, "valueFormat", Kind.STRING, "decimals", Kind.NUMBER, "flipX", Kind.BOOLEAN,
            "flipY", Kind.BOOLEAN, "colorType", Kind.STRING, "style", STYLE);
    /**
     * 各元素型別的繪製欄位；表格的列、資料行、單元格樣式與圖片地址另行處理
     */
    private static final Map<String, Map<String, Object>> TYPE_SPECS = new HashMap<>();

    static {
        TYPE_SPECS.put("text", spec("content", Kind.STRING, "anchor", Kind.STRING,
                "overflow", Kind.STRING, "autoFitFontSize", Kind.BOOLEAN, "minFontSize", Kind.NUMBER,
                "dynamicFontSize", spec("min", Kind.NUMBER, "max", Kind.NUMBER, "fit", Kind.STRING),
                "columns", Kind.NUMBER, "columnGapPt", Kind.NUMBER, "richSpans", new ListOf(RICH_SPAN)));
        TYPE_SPECS.put("image", spec("fit", Kind.STRING, "objectPosition", Kind.STRING,
                "crop", spec("left", Kind.NUMBER, "top", Kind.NUMBER, "right", Kind.NUMBER, "bottom", Kind.NUMBER),
                "borderColor", Kind.STRING, "borderWidth", Kind.NUMBER, "borderRadius", Kind.NUMBER));
        TYPE_SPECS.put("table", spec("showHead", Kind.BOOLEAN, "headerHeight", Kind.NUMBER, "rowHeight", Kind.NUMBER,
                "borderColor", Kind.STRING, "borderWidth", Kind.NUMBER, "borderStyle", Kind.STRING,
                "borderWidths", BORDER_WIDTHS, "merges", new ListOf(MERGE), "stripedColor", Kind.STRING,
                "zebraStripeColor", Kind.STRING, "avoidOrphanHeader", Kind.BOOLEAN, "showPageSubtotal", Kind.BOOLEAN,
                "pageSubtotalLabel", Kind.STRING, "showGrandTotal", Kind.BOOLEAN, "grandTotalLabel", Kind.STRING,
                "repeatHeader", Kind.BOOLEAN, "pagination", Kind.STRING, "zebraParity", Kind.STRING,
                "autoFitFontSize", Kind.BOOLEAN, "minFontSize", Kind.NUMBER, "headerStyle", STYLE, "bodyStyle", STYLE));
        TYPE_SPECS.put("shape", spec("shapeType", Kind.STRING, "fillColor", Kind.STRING, "strokeColor", Kind.STRING,
                "strokeWidth", Kind.NUMBER, "borderRadius", Kind.NUMBER, "startArrow", Kind.BOOLEAN,
                "endArrow", Kind.BOOLEAN, "dashArray", Kind.NUMBER_LIST));
        TYPE_SPECS.put("line", spec("strokeColor", Kind.STRING, "strokeWidth", Kind.NUMBER, "startArrow", Kind.BOOLEAN,
                "endArrow", Kind.BOOLEAN, "dashArray", Kind.NUMBER_LIST));
        TYPE_SPECS.put("ellipse", spec("strokeColor", Kind.STRING, "strokeWidth", Kind.NUMBER, "fillColor", Kind.STRING,
                "dashArray", Kind.NUMBER_LIST));
    }

    /**
     * 可下發的內嵌圖片：PNG、JPEG 的 base64 data URI；分組 1 為格式
     */
    private static final Pattern IMAGE_DATA_URI = Pattern.compile("^data:image/(png|jpeg);base64,", Pattern.CASE_INSENSITIVE);
    /**
     * 單元格樣式的鍵：「行號:列號」
     */
    private static final Pattern CELL_KEY = Pattern.compile("^(\\d+):(\\d+)$");
    /**
     * 底圖 PDF 的 data URI 字首
     */
    private static final String PDF_DATA_URI_PREFIX = "data:application/pdf;base64,";

    /**
     * 快照能否用公開快照表達：沒有影響輸出、公開快照又不帶的後設資料和底圖原生文字編輯
     *
     * @param snapshot 填好資料的快照
     * @return 能表達時為 true；否則呼叫方報錯，不下發公開快照
     */
    public static boolean isSupported(JSONObject snapshot) {
        // 1. 後設資料：水印、起始頁碼、書籤等公開快照不帶，帶了輸出就不一致
        JSONObject metadata = snapshot.getJSONObject("metadata");
        for (String key : UNSUPPORTED_METADATA) {
            if (metadata != null && isPresent(metadata.get(key))) {
                return false;
            }
        }
        // 2. 底圖原生文字的編輯、隱藏：公開底圖是圖片，表達不了
        JSONObject editState = snapshot.getJSONObject("editState");
        return editState == null || (!isPresent(editState.get("nativeTextSpansByPage"))
                && !isPresent(editState.get("suppressedSourceIds")));
    }

    /**
     * 只有底圖、沒有元素、後設資料和資源的快照副本：呼叫方按公開輸出生成底圖頁為圖片的 PDF。
     * 只在 {@link #isSupported(JSONObject)} 時使用，去掉的後設資料不影響底圖頁的輸出
     *
     * @param snapshot 填好資料的快照，不會被修改
     * @return 快照副本；快照沒有底圖時為 null
     */
    public static JSONObject baseOnly(JSONObject snapshot) {
        if (snapshot.getJSONObject("sourceDocumentRef") == null) {
            return null;
        }
        JSONObject copy = JSON.parseObject(snapshot.toJSONString());
        copy.put("editState", new JSONObject().fluentPut("elementsByPage", new JSONObject())
                .fluentPut("elementOrderByPage", new JSONObject()));
        copy.put("metadata", new JSONObject());
        copy.remove("resourceBindings");
        return copy;
    }

    /**
     * 按白名單組裝公開快照，不修改傳入的快照
     *
     * @param snapshot 填好資料的快照
     * @param basePdf  {@link #baseOnly(JSONObject)} 按公開輸出生成的 PDF；快照沒有底圖時為 null
     * @return 公開快照
     */
    public static JSONObject build(JSONObject snapshot, byte[] basePdf) {
        JSONObject doc = snapshot.getJSONObject("document");
        List<String> pageOrder = strings(doc != null ? doc.get("pageOrder") : null);
        JSONObject result = new JSONObject();
        putIfPresent(result, "schema", project(snapshot.get("schema"), Kind.STRING));
        putIfPresent(result, "schemaVersion", project(snapshot.get("schemaVersion"), Kind.SCALAR));
        // 快照編號、名稱換成固定值，不帶設計時的
        result.fluentPut("id", "pdf-share").fluentPut("rev", 1).fluentPut("name", "share");
        // 1. 底圖：公開輸出的 PDF，逐頁對應 pageOrder
        boolean hasBase = basePdf != null && snapshot.getJSONObject("sourceDocumentRef") != null;
        if (hasBase) {
            result.put("sourceDocumentRef", new JSONObject().fluentPut("id", "src-share").fluentPut("mimeType", "application/pdf")
                    .fluentPut("dataUri", PDF_DATA_URI_PREFIX + Base64.getEncoder().encodeToString(basePdf))
                    .fluentPut("pageCount", pageOrder.size()));
        }
        // 2. 文件與頁面：只留 pageOrder 裡的頁面；引用底圖的頁面改為引用公開底圖的同序號頁
        JSONObject document = pick(doc, DOCUMENT);
        document.put("pageOrder", new JSONArray(pageOrder));
        JSONObject pages = new JSONObject();
        JSONObject sourcePages = doc != null ? doc.getJSONObject("pages") : null;
        for (int i = 0; i < pageOrder.size(); i++) {
            Object page = sourcePages != null ? sourcePages.get(pageOrder.get(i)) : null;
            if (!(page instanceof Map)) {
                continue;
            }
            JSONObject picked = pick(page, PAGE);
            if (hasBase && ((Map<?, ?>) page).get("sourcePageNumber") != null) {
                picked.put("sourcePageNumber", i + 1);
            }
            pages.put(pageOrder.get(i), picked);
        }
        document.put("pages", pages);
        result.put("document", document);
        // 3. 元素與繪製順序：按繪製順序（沒有時按元素表）逐個複製，跳過隱藏元素；記下圖片引用的資源
        JSONObject editState = snapshot.getJSONObject("editState");
        JSONObject elementsByPage = editState != null ? editState.getJSONObject("elementsByPage") : null;
        JSONObject orderByPage = editState != null ? editState.getJSONObject("elementOrderByPage") : null;
        JSONObject resultElements = new JSONObject();
        JSONObject resultOrder = new JSONObject();
        Set<String> resourceIds = new LinkedHashSet<>();
        for (String pageId : pageOrder) {
            JSONObject elements = elementsByPage != null ? elementsByPage.getJSONObject(pageId) : null;
            JSONObject picked = new JSONObject();
            List<String> order = new ArrayList<>();
            Collection<String> ids = orderByPage != null && orderByPage.get(pageId) instanceof List
                    ? strings(orderByPage.get(pageId)) : elements != null ? elements.keySet() : Collections.<String>emptyList();
            for (String id : ids) {
                Object element = elements != null ? elements.get(id) : null;
                if (!(element instanceof Map) || Boolean.TRUE.equals(((Map<?, ?>) element).get("hidden"))) {
                    continue;
                }
                // 元素編號換成中性編號（同頁按繪製順序），不帶設計時的編號
                String publicId = "e" + (picked.size() + 1);
                picked.put(publicId, element((Map<?, ?>) element, resourceIds).fluentPut("id", publicId));
                order.add(publicId);
            }
            resultElements.put(pageId, picked);
            resultOrder.put(pageId, order);
        }
        result.put("editState", new JSONObject().fluentPut("elementsByPage", resultElements)
                .fluentPut("elementOrderByPage", resultOrder));
        // 4. 資源：只留被圖片引用、內嵌的 PNG、JPEG（字型等其他資源不帶）
        JSONObject resources = new JSONObject();
        JSONObject sourceResources = snapshot.getJSONObject("resourceBindings");
        for (String id : resourceIds) {
            Object binding = sourceResources != null ? sourceResources.get(id) : null;
            if (!(binding instanceof Map) || !"image".equals(((Map<?, ?>) binding).get("type"))) {
                continue;
            }
            Object dataUri = ((Map<?, ?>) binding).get("dataUri");
            String format = imageFormat(dataUri);
            if (format != null) {
                resources.put(id, new JSONObject().fluentPut("id", id).fluentPut("type", "image")
                        .fluentPut("mimeType", "image/" + format).fluentPut("dataUri", dataUri));
            }
        }
        result.put("resourceBindings", resources);
        // 5. 後設資料：一律不帶
        result.put("metadata", new JSONObject());
        return result;
    }

    /**
     * 一個元素的繪製欄位；不在瀏覽器生成範圍內的型別只留型別、位置
     *
     * @param element     元素
     * @param resourceIds 圖片引用的資源編號，引用到的追加進來
     * @return 公開的元素，不含編號
     */
    private static JSONObject element(Map<?, ?> element, Set<String> resourceIds) {
        // 1. 共有欄位；不在範圍內的型別只留型別、位置，由瀏覽器端的驗證報錯
        JSONObject result = pick(element, ELEMENT);
        String type = result.getString("type");
        Map<String, Object> typeSpec = type != null ? TYPE_SPECS.get(type) : null;
        if (typeSpec == null) {
            JSONObject minimal = new JSONObject();
            putIfPresent(minimal, "type", result.get("type"));
            putIfPresent(minimal, "transform", result.get("transform"));
            return minimal;
        }
        // 2. 各型別的繪製欄位，及另行處理的欄位
        result.putAll(pick(element, typeSpec));
        switch (type) {
            case "text":
                // 文字固定按字面輸出（同服務端）：不帶 inline-markdown，content 裡的連結寫法不會變成可點選的連結標註
                result.put("textFormat", "plain");
                break;
            case "image":
                // 圖片地址、資源引用：只留內嵌的 PNG、JPEG；資源是否同樣格式在組裝資源時再判斷
                if (imageFormat(element.get("src")) != null) {
                    result.put("src", element.get("src"));
                }
                Object resourceId = element.get("resourceId");
                if (resourceId instanceof String && !((String) resourceId).isEmpty()) {
                    result.put("resourceId", resourceId);
                    resourceIds.add((String) resourceId);
                }
                break;
            case "table":
                // 列的欄位名換成中性編號：資料已填進 rows（按列順序），不再需要欄位名
                JSONArray columns = new JSONArray();
                Object sourceColumns = element.get("columns");
                if (sourceColumns instanceof List) {
                    List<?> list = (List<?>) sourceColumns;
                    for (int i = 0; i < list.size(); i++) {
                        Object column = list.get(i);
                        JSONObject picked = column instanceof Map ? pick(column, COLUMN) : new JSONObject();
                        columns.add(picked.fluentPut("id", "c" + i).fluentPut("field", "c" + i));
                    }
                }
                result.put("columns", columns);
                putIfPresent(result, "rows", rows(element.get("rows"), columns.size()));
                putIfPresent(result, "cellStyles", cellStyles(element.get("cellStyles"), columns.size()));
                break;
            default:
                break;
        }
        return result;
    }

    /**
     * 表格資料行：每行只留可見列數以內的單元格，單元格只留字串、數值、布林，其他為空串；不是陣列的行為空行（同服務端輸出）
     *
     * @param value       資料行
     * @param columnCount 可見列數
     * @return 公開的資料行；不是陣列時為 null（不帶）
     */
    private static JSONArray rows(Object value, int columnCount) {
        if (!(value instanceof List)) {
            return null;
        }
        JSONArray rows = new JSONArray();
        for (Object row : (List<?>) value) {
            JSONArray cells = new JSONArray();
            if (row instanceof List) {
                List<?> sourceCells = (List<?>) row;
                for (int c = 0; c < Math.min(sourceCells.size(), columnCount); c++) {
                    Object cell = sourceCells.get(c);
                    cells.add(isScalar(cell) ? cell : "");
                }
            }
            rows.add(cells);
        }
        return rows;
    }

    /**
     * 單元格樣式：只留「行號:列號」且在可見列內的，樣式按白名單複製；行號、列號超出 int 範圍的跳過
     *
     * @param value       單元格樣式，鍵為「行號:列號」
     * @param columnCount 可見列數
     * @return 公開的單元格樣式；不是物件時為 null（不帶）
     */
    private static JSONObject cellStyles(Object value, int columnCount) {
        if (!(value instanceof Map)) {
            return null;
        }
        JSONObject result = new JSONObject();
        ((Map<?, ?>) value).forEach((key, style) -> {
            Matcher matcher = key instanceof String ? CELL_KEY.matcher((String) key) : null;
            if (matcher == null || !matcher.matches() || !(style instanceof Map)) {
                return;
            }
            Integer row = parseIndex(matcher.group(1));
            Integer col = parseIndex(matcher.group(2));
            if (row != null && col != null && col < columnCount) {
                result.put((String) key, pick(style, STYLE));
            }
        });
        return result;
    }

    /**
     * 單元格樣式鍵裡的行號、列號（只含數字）
     *
     * @param digits 數字串
     * @return 行號或列號；超出 int 範圍時為 null
     */
    private static Integer parseIndex(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 按 spec 複製物件：只複製已定義的鍵，且值與定義的型別相符
     *
     * @param source 源物件；不是物件時返回空物件
     * @param spec   欄位定義，見 {@link #spec(Object...)}
     * @return 複製結果
     */
    private static JSONObject pick(Object source, Map<String, Object> spec) {
        JSONObject result = new JSONObject();
        if (!(source instanceof Map)) {
            return result;
        }
        Map<?, ?> map = (Map<?, ?>) source;
        spec.forEach((key, kind) -> putIfPresent(result, key, project(map.get(key), kind)));
        return result;
    }

    /**
     * 按型別複製一個值
     *
     * @param value 值
     * @param kind  型別：{@link Kind}、{@link ListOf}，或巢狀物件的 spec
     * @return 複製結果；型別不符時為 null（不復制）
     */
    private static Object project(Object value, Object kind) {
        // 1. 簡單型別
        if (kind instanceof Kind) {
            switch ((Kind) kind) {
                case STRING:
                    return value instanceof String ? value : null;
                case NUMBER:
                    return value instanceof Number ? value : null;
                case BOOLEAN:
                    return value instanceof Boolean ? value : null;
                case SCALAR:
                    return isScalar(value) ? value : null;
                case NUMBER_LIST:
                    return listOf(value, Number.class);
                case STRING_LIST:
                    return listOf(value, String.class);
                default:
                    return null;
            }
        }
        // 2. 物件陣列：逐項按 spec 複製，不是物件的項不帶
        if (kind instanceof ListOf) {
            if (!(value instanceof List)) {
                return null;
            }
            JSONArray result = new JSONArray();
            for (Object item : (List<?>) value) {
                if (item instanceof Map) {
                    result.add(pick(item, ((ListOf) kind).spec));
                }
            }
            return result;
        }
        // 3. 巢狀物件
        if (kind instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> spec = (Map<String, Object>) kind;
            return value instanceof Map ? pick(value, spec) : null;
        }
        return null;
    }

    /**
     * 每項都是指定型別的陣列
     *
     * @param value    值
     * @param itemType 每項的型別
     * @return 陣列副本；不是陣列或有一項型別不符時為 null（整個不復制）
     */
    private static JSONArray listOf(Object value, Class<?> itemType) {
        if (!(value instanceof List)) {
            return null;
        }
        List<?> items = (List<?>) value;
        if (!items.stream().allMatch(itemType::isInstance)) {
            return null;
        }
        return new JSONArray(items);
    }

    /**
     * 陣列中的字串項（頁面順序、繪製順序）
     *
     * @param value 值；不是陣列時返回空列表
     * @return 字串項，其他項跳過
     */
    private static List<String> strings(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                if (item instanceof String) {
                    result.add((String) item);
                }
            }
        }
        return result;
    }

    /**
     * 可下發的內嵌圖片的格式
     *
     * @param dataUri 圖片地址
     * @return png 或 jpeg；不是 PNG、JPEG 的 base64 data URI 時為 null
     */
    private static String imageFormat(Object dataUri) {
        if (!(dataUri instanceof String)) {
            return null;
        }
        Matcher matcher = IMAGE_DATA_URI.matcher((String) dataUri);
        return matcher.find() ? matcher.group(1).toLowerCase(Locale.ROOT) : null;
    }

    /**
     * 是否為字串、數值、布林之一
     */
    private static boolean isScalar(Object value) {
        return value instanceof String || value instanceof Number || value instanceof Boolean;
    }

    /**
     * 值不為 null 時放入
     */
    private static void putIfPresent(JSONObject target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    /**
     * 按鍵值對組裝 spec（保持順序）
     *
     * @param keyKinds 依次為欄位名、型別（{@link Kind}、{@link ListOf} 或巢狀的 spec）
     * @return 只讀的 spec
     */
    private static Map<String, Object> spec(Object... keyKinds) {
        Map<String, Object> spec = new LinkedHashMap<>();
        for (int i = 0; i < keyKinds.length; i += 2) {
            spec.put((String) keyKinds[i], keyKinds[i + 1]);
        }
        return Collections.unmodifiableMap(spec);
    }

    /**
     * 值是否算設定了：同前端 createAjPdfValidator 對後設資料的判斷（null、false、空串、空物件、空陣列為沒有設定）
     */
    private static boolean isPresent(Object value) {
        if (value == null || Boolean.FALSE.equals(value) || "".equals(value)) {
            return false;
        }
        if (value instanceof Map) {
            return !((Map<?, ?>) value).isEmpty();
        }
        if (value instanceof Collection) {
            return !((Collection<?>) value).isEmpty();
        }
        return true;
    }

}
