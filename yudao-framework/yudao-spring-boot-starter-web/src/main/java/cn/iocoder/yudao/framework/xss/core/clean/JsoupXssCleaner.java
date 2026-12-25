package cn.iocoder.yudao.framework.xss.core.clean;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

/**
 * 基於 JSONP 實現 XSS 過濾字串
 */
public class JsoupXssCleaner implements XssCleaner {

    private final Safelist safelist;

    /**
     * 用於在 src 屬性使用相對路徑時，強制轉換為絕對路徑。 為空時不處理，值應為絕對路徑的字首（包含協議部分）
     */
    private final String baseUri;

    /**
     * 無參構造，預設使用 {@link JsoupXssCleaner#buildSafelist} 方法構建一個安全列表
     */
    public JsoupXssCleaner() {
        this.safelist = buildSafelist();
        this.baseUri = "";
    }

    /**
     * 構建一個 Xss 清理的 Safelist 規則。
     * 基於 Safelist#relaxed() 的基礎上:
     * 1. 擴充套件支援了 style 和 class 屬性
     * 2. a 標籤額外支援了 target 屬性
     * 3. img 標籤額外支援了 data 協議，便於支援 base64
     *
     * @return Safelist
     */
    private Safelist buildSafelist() {
        // 使用 jsoup 提供的預設的
        Safelist relaxedSafelist = Safelist.relaxed();
        // 富文字編輯時一些樣式是使用 style 來進行實現的
        // 比如紅色字型 style="color:red;", 所以需要給所有標籤新增 style 屬性
        // 注意：style 屬性會有注入風險 <img STYLE="background-image:url(javascript:alert('XSS'))">
        relaxedSafelist.addAttributes(":all", "style", "class");
        // 保留 a 標籤的 target 屬性
        relaxedSafelist.addAttributes("a", "target");
        // 支援img 為base64
        relaxedSafelist.addProtocols("img", "src", "data");

        // 保留相對路徑, 保留相對路徑時，必須提供對應的 baseUri 屬性，否則依然會被刪除
        // WHITELIST.preserveRelativeLinks(false);

        // 移除 a 標籤和 img 標籤的一些協議限制，這會導致 xss 防注入失效，如 <img src=javascript:alert("xss")>
        // 雖然可以重寫 WhiteList#isSafeAttribute 來處理，但是有隱患，所以暫時不支援相對路徑
        // WHITELIST.removeProtocols("a", "href", "ftp", "http", "https", "mailto");
        // WHITELIST.removeProtocols("img", "src", "http", "https");
        return relaxedSafelist;
    }

    @Override
    public String clean(String html) {
        return Jsoup.clean(html, baseUri, safelist, new Document.OutputSettings().prettyPrint(false));
    }

}

