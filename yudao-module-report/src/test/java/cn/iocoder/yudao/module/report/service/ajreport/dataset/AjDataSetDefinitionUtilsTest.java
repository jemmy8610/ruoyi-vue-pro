package cn.iocoder.yudao.module.report.service.ajreport.dataset;

import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AjDataSetDefinitionUtils} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class AjDataSetDefinitionUtilsTest {

    @Test
    public void testParseDataSetDefinitions_empty() throws IOException {
        // 內容為空或只有空白時是空列表；內容為 JSON 的 null 時是 null，由呼叫方區分處理
        assertTrue(AjDataSetDefinitionUtils.parseDataSetDefinitions(null).isEmpty());
        assertTrue(AjDataSetDefinitionUtils.parseDataSetDefinitions(new byte[0]).isEmpty());
        assertTrue(AjDataSetDefinitionUtils.parseDataSetDefinitions(bytes(" \n\t ")).isEmpty());
        assertNull(AjDataSetDefinitionUtils.parseDataSetDefinitions(bytes("null")));
    }

    @Test
    public void testParseDataSetDefinitions() throws IOException {
        // 文字逐字保留，多餘的欄位忽略
        List<AjDataSetDefinitionBO> definitions = AjDataSetDefinitionUtils.parseDataSetDefinitions(bytes(
                "[{\"code\":\"ds1\",\"query\":\"select '<b>' from t\",\"cacheTime\":60,\"unknown\":1}]"));
        assertEquals(1, definitions.size());
        assertEquals("ds1", definitions.get(0).getCode());
        assertEquals("select '<b>' from t", definitions.get(0).getQuery());
        assertEquals(60, definitions.get(0).getCacheTime());
    }

    @Test
    public void testParseDataSetDefinitions_invalid() {
        // 不是陣列、元素不是物件、字串欄位給數字、整數欄位給小數、末尾有多餘內容時整體拒絕
        for (String json : new String[]{"{\"code\":\"ds1\"}", "[1]", "[{\"code\":1}]", "[{\"cacheTime\":1.5}]",
                "[{\"code\":\"ds1\"}] []", "[{\"code\":\"ds1\"}"}) {
            assertThrows(IOException.class, () -> AjDataSetDefinitionUtils.parseDataSetDefinitions(bytes(json)), json);
        }
    }

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }

}
