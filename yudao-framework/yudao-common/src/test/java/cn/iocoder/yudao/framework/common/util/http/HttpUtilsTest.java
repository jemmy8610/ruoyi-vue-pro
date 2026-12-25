package cn.iocoder.yudao.framework.common.util.http;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link HttpUtils} 的單元測試
 */
public class HttpUtilsTest {

    @Test
    public void testEncodeUrlPath() {
        // 準備引數
        String path = "avatar/中文 100%+檔案.jpg";

        // 呼叫
        String result = HttpUtils.encodeUrlPath(path);

        // 斷言
        assertEquals("avatar/%E4%B8%AD%E6%96%87%20100%25+%E6%96%87%E4%BB%B6.jpg", result);
    }

    @Test
    public void testDecodeUrlPath() {
        // 準備引數：+ 是路徑字元，不應該按 query parameter 語義解碼為空格
        String path = "avatar/%E4%B8%AD%E6%96%87%20100%25+%E6%96%87%E4%BB%B6.jpg";

        // 呼叫
        String result = HttpUtils.decodeUrlPath(path);

        // 斷言
        assertEquals("avatar/中文 100%+檔案.jpg", result);
    }

    @Test
    public void testRemoveUrlPathQueryAndFragment() {
        assertEquals("avatar/test.jpg", HttpUtils.removeUrlPathQueryAndFragment("avatar/test.jpg?token=1#preview"));
        assertEquals("avatar/test.jpg", HttpUtils.removeUrlPathQueryAndFragment("avatar/test.jpg#preview?token=1"));
    }

    @Test
    public void testReplaceUrlQuery_replace() {
        // 準備引數
        String url = "https://www.iocoder.cn/path?a=1&b=2";
        // 呼叫
        String result = HttpUtils.replaceUrlQuery(url, "a", "3");
        // 斷言：被替換的 key 會移到末尾，原順序的其它引數保留
        assertEquals("https://www.iocoder.cn/path?b=2&a=3", result);
    }

    @Test
    public void testReplaceUrlQuery_add() {
        // 準備引數
        String url = "https://www.iocoder.cn/path?a=1";
        // 呼叫
        String result = HttpUtils.replaceUrlQuery(url, "b", "2");
        // 斷言
        assertEquals("https://www.iocoder.cn/path?a=1&b=2", result);
    }

    @Test
    public void testReplaceUrlQuery_noQuery() {
        // 準備引數：原 URL 沒有 query
        String url = "https://www.iocoder.cn/path";
        // 呼叫
        String result = HttpUtils.replaceUrlQuery(url, "a", "1");
        // 斷言
        assertEquals("https://www.iocoder.cn/path?a=1", result);
    }

    @Test
    public void testReplaceUrlQuery_emptyValue() {
        // 準備引數：value 為空字串
        String url = "https://www.iocoder.cn/path?a=1";
        // 呼叫
        String result = HttpUtils.replaceUrlQuery(url, "a", "");
        // 斷言：保留 key，value 為空
        assertEquals("https://www.iocoder.cn/path?a=", result);
    }

}
