package cn.iocoder.yudao.framework.common.util.json;

import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link JsonUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class JsonUtilsTest {

    @Test
    public void testParseTreeQuietly() {
        // 呼叫，並斷言：解析成功
        JsonNode array = JsonUtils.parseTreeQuietly("[\"a\", 1]");
        assertNotNull(array);
        assertTrue(array.isArray());
        assertEquals("a", array.get(0).asText());
        JsonNode object = JsonUtils.parseTreeQuietly(" {\"name\": \"芋道\"} ");
        assertNotNull(object);
        assertEquals("芋道", object.get("name").asText());
        // 呼叫，並斷言：為空時返回 null
        assertNull(JsonUtils.parseTreeQuietly(null));
        assertNull(JsonUtils.parseTreeQuietly(""));
        // 呼叫，並斷言：格式不正確時返回 null，不丟擲異常
        assertNull(JsonUtils.parseTreeQuietly("這是幾個標題：標題一"));
        assertNull(JsonUtils.parseTreeQuietly("[\"a\""));
    }

}
