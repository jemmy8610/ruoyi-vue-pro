package cn.iocoder.yudao.module.report.service.ajreport.document.handler;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * {@link AjDocumentSetParamUtils} 的單元測試類
 *
 * @author 芋道原始碼
 */
public class AjDocumentSetParamUtilsTest {

    @Test
    public void testMergeSetParam_onlyOneSide() {
        JSONObject base = JSON.parseObject("{\"ds\":{\"a\":1}}");
        JSONObject overrides = JSON.parseObject("{\"ds\":{\"b\":2}}");
        // 都為空時返回 null；只有一方時直接返回該方
        assertNull(AjDocumentSetParamUtils.mergeSetParam(null, null));
        assertSame(base, AjDocumentSetParamUtils.mergeSetParam(base, null));
        assertSame(overrides, AjDocumentSetParamUtils.mergeSetParam(null, overrides));
    }

    @Test
    public void testMergeSetParam() {
        JSONObject base = JSON.parseObject("{\"ds1\":{\"a\":1,\"b\":2},\"ds2\":{\"c\":3},\"ds3\":\"bad\",\"ds4\":{\"d\":4}}");
        JSONObject overrides = JSON.parseObject("{\"ds1\":{\"b\":20,\"e\":5},\"ds3\":{\"f\":6},\"ds4\":null,\"ds5\":{\"g\":7}}");

        JSONObject merged = AjDocumentSetParamUtils.mergeSetParam(base, overrides);
        // 同一資料集按引數覆蓋，沒出現的引數沿用儲存的
        assertEquals(JSON.parseObject("{\"a\":1,\"b\":20,\"e\":5}"), merged.getJSONObject("ds1"));
        // 請求沒有的資料集沿用儲存的；請求裡值為 null 的資料集不覆蓋
        assertEquals(JSON.parseObject("{\"c\":3}"), merged.getJSONObject("ds2"));
        assertEquals(JSON.parseObject("{\"d\":4}"), merged.getJSONObject("ds4"));
        // 儲存的不是物件時直接用請求的；儲存裡沒有的資料集用請求的
        assertEquals(JSON.parseObject("{\"f\":6}"), merged.getJSONObject("ds3"));
        assertEquals(JSON.parseObject("{\"g\":7}"), merged.getJSONObject("ds5"));
        // 不修改入參
        assertEquals(JSON.parseObject("{\"a\":1,\"b\":2}"), base.getJSONObject("ds1"));
        assertEquals("bad", base.get("ds3"));
    }

}
