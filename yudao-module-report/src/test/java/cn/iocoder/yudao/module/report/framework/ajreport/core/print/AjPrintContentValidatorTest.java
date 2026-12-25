package cn.iocoder.yudao.module.report.framework.ajreport.core.print;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_PRINT_CONTENT_INVALID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AjPrintContentValidator} 的單元測試
 *
 * @author 芋道原始碼
 */
public class AjPrintContentValidatorTest {

    /**
     * 一個合法範本，只含一個面板，元素由呼叫方給出
     */
    private static String template(String elements) {
        return template("", "\"printElements\":[" + elements + "]");
    }

    private static String template(String envelopeExtra, String panelBody) {
        return "{\"paper\":{\"width\":210,\"height\":297}," + envelopeExtra
                + "\"template\":{\"panels\":[{" + panelBody + "}]}}";
    }

    private static String element(String type, String options) {
        return "{\"printElementType\":{\"type\":\"" + type + "\"},\"options\":" + options + "}";
    }

    private static void assertInvalid(String content, String position) {
        ServiceException ex = assertThrows(ServiceException.class, () -> AjPrintContentValidator.validateAndNormalize(content));
        assertEquals(AJ_PRINT_CONTENT_INVALID.getCode(), ex.getCode());
        assertTrue(ex.getMessage().contains(position), "錯誤資訊應含位置 " + position + "，實際：" + ex.getMessage());
    }

    @Test
    public void testValidate_valid() {
        String text = element("text", "{\"field\":\"order.orderNo\",\"textType\":\"barcode\",\"left\":10,\"x-unknown\":{\"a\":1}}");
        String image = element("image", "{\"src\":\"/admin-api/infra/file/1.png\"}");
        String table = element("table", "{\"field\":\"items\",\"columns\":[[{\"field\":\"名稱\",\"tableTextType\":\"sequence\","
                + "\"formatter\":\"\",\"rowsColumnsMergeClean\":true}]]}");
        String content = template("\"x-extra\":[1,2],", "\"paperNumberFormat\":\"第 page 頁\",\"printElements\":["
                + text + "," + image + "," + table + "," + element("hline", "{}") + "]");
        assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(content));
    }

    @Test
    public void testValidate_minimalEnvelope() {
        assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize("{\"template\":{\"panels\":[{}]}}"));
        // 外層其它鍵（如早期內容裡的 formatVersion、engine）不影響驗證，規範化後丟棄
        assertEquals("{\"paper\":{\"width\":210},\"template\":{\"panels\":[{}]}}",
                AjPrintContentValidator.validateAndNormalize("{\"formatVersion\":1,\"engine\":\"hiprint\","
                        + "\"template\":{\"panels\":[{}]},\"paper\":{\"width\":210}}"));
    }

    @Test
    public void testValidate_contentShape() {
        assertInvalid(null, "content");
        assertInvalid("  ", "content");
        assertInvalid("not json", "content");
        assertInvalid("[1]", "content");
    }

    @Test
    public void testValidate_envelope() {
        assertInvalid("{\"paper\":[],\"template\":{\"panels\":[{}]}}", "paper");
        assertInvalid("{\"paper\":{\"width\":0},\"template\":{\"panels\":[{}]}}", "paper.width");
        assertInvalid("{\"paper\":{\"height\":\"a\"},\"template\":{\"panels\":[{}]}}", "paper.height");
        assertInvalid("{}", "template");
        assertInvalid("{\"template\":{}}", "template.panels");
        assertInvalid("{\"template\":{\"panels\":[]}}", "template.panels");
        assertInvalid("{\"template\":{\"panels\":[1]}}", "template.panels[0]");
    }

    @Test
    public void testValidate_noBusinessLimits() {
        // 不設面板數、元素總數等業務上限
        StringBuilder panels = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            panels.append(i == 0 ? "{}" : ",{}");
        }
        assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(
                "{\"template\":{\"panels\":[" + panels + "]}}"));
        StringBuilder elements = new StringBuilder();
        for (int i = 0; i < 6000; i++) {
            elements.append(i == 0 ? "" : ",").append(element("hline", "{}"));
        }
        assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(
                "{\"template\":{\"panels\":[{\"printElements\":[" + elements + "]}]}}"));
    }

    @Test
    public void testValidate_elementTypes() {
        assertInvalid(template(element("html", "{}")), "template.panels[0].printElements[0].printElementType.type");
        assertInvalid(template(element("unknown", "{}")), "printElementType.type");
        assertInvalid(template("{\"options\":{}}"), "printElements[0].printElementType");
        assertInvalid(template("1"), "printElements[0]");
        assertInvalid(template(element("text", "[]")), "printElements[0].options");
        assertInvalid(template("{\"printElementType\":{\"type\":\"text\"}},{\"printElementType\":{}}"), "printElements[1].printElementType.type");
        assertInvalid(template("", "\"printElements\":{}"), "template.panels[0].printElements");
    }

    @Test
    public void testValidate_scriptKeys() {
        for (String key : new String[]{"formatter", "formatter2", "styler", "styler2", "footerFormatter", "groupFooterFormatter",
                "tableSummaryFormatter", "renderFormatter", "rowStyler", "stylerHeader", "rowsColumnsMerge", "FORMATTER"}) {
            assertInvalid(template(element("text", "{\"" + key + "\":\"function(){return 1}\"}")),
                    "template.panels[0].printElements[0].options." + key);
        }
        // 值為 true / 物件 / 數字 也屬於非空
        assertInvalid(template(element("text", "{\"rowsColumnsMerge\":true}")), "options.rowsColumnsMerge");
        // 值為 null、空串放行
        assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(
                template(element("text", "{\"formatter\":null,\"styler\":\"\"}"))));
        // 巢狀在 options 深處
        assertInvalid(template(element("text", "{\"a\":{\"b\":[{\"formatter\":\"x\"}]}}")), "options.a.b[0].formatter");
        // 面板級
        assertInvalid(template("", "\"formatter\":\"x\",\"printElements\":[]"), "template.panels[0].formatter");
        // 表格列
        assertInvalid(template(element("table", "{\"columns\":[[{\"field\":\"a\",\"formatter2\":\"x\"}]]}")),
                "template.panels[0].printElements[0].options.columns[0][0].formatter2");
        assertInvalid(template(element("table", "{\"columns\":[[{\"field\":\"a\",\"stylerHeader\":\"x\"}]]}")),
                "columns[0][0].stylerHeader");
    }

    @Test
    public void testValidate_paperNumberFormat() {
        // 引擎預設格式就是 ${paperNo}-${paperCount}：只放行這兩個佔位符
        assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(
                template("", "\"paperNumberFormat\":\"第 ${paperNo} 頁 / 共 ${paperCount} 頁\"")));
        assertInvalid(template("", "\"paperNumberFormat\":\"${alert(1)}\""), "template.panels[0].paperNumberFormat");
        assertInvalid(template("", "\"paperNumberFormat\":\"${paperNo}${'x'}\""), "paperNumberFormat");
        for (String bad : new String[]{"a`b", "a$b", "a\\\\b", "a{b", "a}b", "${paperNo", "$paperNo}"}) {
            assertInvalid(template("", "\"paperNumberFormat\":\"" + bad + "\""), "paperNumberFormat");
        }
        assertInvalid(template("", "\"paperNumberFormat\":1"), "paperNumberFormat");
    }

    @Test
    public void testValidate_textTypes() {
        assertInvalid(template(element("text", "{\"textType\":\"html\"}")), "options.textType");
        assertInvalid(template(element("table", "{\"columns\":[[{\"tableTextType\":\"html\"}]]}")),
                "columns[0][0].tableTextType");
        assertInvalid(template(element("table", "{\"columns\":[{}]}")), "options.columns[0]");
        assertInvalid(template(element("table", "{\"columns\":{}}")), "options.columns");
    }

    @Test
    public void testValidate_imageSrc() {
        for (String ok : new String[]{"", "/a/b.png", "http://x.com/a.png", "https://x.com/a.png", "data:image/png;base64,AAAA",
                "data:image/jpeg;base64,AAAA", "data:image/gif;base64,AAAA", "data:image/webp;base64,AAAA"}) {
            assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(template(element("image", "{\"src\":\"" + ok + "\"}"))),
                    ok);
        }
        for (String bad : new String[]{"javascript:alert(1)", "data:text/html;base64,AAAA", "data:image/svg+xml;base64,AAAA",
                "//evil.com/a.png", "ftp://x.com/a.png", "a/b.png", "file:///etc/passwd"}) {
            assertInvalid(template(element("image", "{\"src\":\"" + bad + "\"}")), "printElements[0].options.src");
        }
        assertInvalid(template(element("image", "{\"src\":1}")), "options.src");
    }

    @Test
    public void testValidate_field() {
        for (String ok : new String[]{"order.orderNo", "a-b_c", "訂單.編號", "A1"}) {
            assertDoesNotThrow(() -> AjPrintContentValidator.validateAndNormalize(template(element("text", "{\"field\":\"" + ok + "\"}"))), ok);
        }
        for (String bad : new String[]{"", "a b", "a;b", "a$b", "<img>", "a/b"}) {
            assertInvalid(template(element("text", "{\"field\":\"" + bad + "\"}")), "options.field");
        }
        assertInvalid(template(element("text", "{\"field\":1}")), "options.field");
        assertInvalid(template(element("table", "{\"columns\":[[{\"field\":\"a b\"}]]}")), "columns[0][0].field");
    }

}
