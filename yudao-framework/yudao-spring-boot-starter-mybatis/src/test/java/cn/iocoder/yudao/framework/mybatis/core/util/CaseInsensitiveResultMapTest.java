package cn.iocoder.yudao.framework.mybatis.core.util;

import cn.hutool.core.map.MapUtil;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedCaseInsensitiveMap;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link CaseInsensitiveResultMap} 的單元測試
 *
 * @author 芋道原始碼
 */
public class CaseInsensitiveResultMapTest {

    @Test
    public void testGet_ignoreCase() {
        // 準備引數
        CaseInsensitiveResultMap<Object> map = new CaseInsensitiveResultMap<>();
        map.put("conversationId", 1024L);

        // 呼叫，並斷言：PostgreSQL 小寫、Oracle 大寫，都可以取到值
        assertEquals(1024L, map.get("conversationId"));
        assertEquals(1024L, map.get("conversationid"));
        assertEquals(1024L, map.get("CONVERSATIONID"));
        assertTrue(map.containsKey("CONVERSATIONID"));
        assertEquals(1024L, MapUtil.getLong(map, "conversationid"));
        // 斷言：保留原始的 key
        assertEquals(Collections.singletonList("conversationId"), new ArrayList<>(map.keySet()));
    }

    @Test
    public void testPut_nullValue() {
        // 準備引數
        CaseInsensitiveResultMap<Object> map = new CaseInsensitiveResultMap<>();
        map.put("sum_count", null);

        // 呼叫，並斷言
        assertTrue(map.containsKey("SUM_COUNT"));
        assertNull(map.get("SUM_COUNT"));
        assertEquals(0, MapUtil.getInt(map, "SUM_COUNT", 0));
    }

    @Test
    public void testPut_sameKeyIgnoreCase() {
        // 準備引數
        CaseInsensitiveResultMap<Object> map = new CaseInsensitiveResultMap<>();

        // 呼叫：僅大小寫不同的 key
        map.put("id", 1L);
        map.put("ID", 2L);

        // 斷言：合併為一個，保留後寫入的 key 和值
        assertEquals(1, map.size());
        assertEquals(2L, map.get("id"));
        assertEquals(Collections.singletonList("ID"), new ArrayList<>(map.keySet()));
    }

    @Test
    public void testGet_turkishDefaultLocale() {
        Locale defaultLocale = Locale.getDefault();
        try {
            // 準備引數：土耳其語下，大寫 I 轉小寫為無點的 ı
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            CaseInsensitiveResultMap<Object> map = new CaseInsensitiveResultMap<>();
            map.put("CONVERSATIONID", 1024L);
            LinkedCaseInsensitiveMap<Object> defaultLocaleMap = new LinkedCaseInsensitiveMap<>();
            defaultLocaleMap.put("CONVERSATIONID", 1024L);

            // 呼叫，並斷言：固定 Locale.ROOT，不受預設 Locale 影響
            assertEquals(1024L, map.get("conversationId"));
            // 斷言：使用預設 Locale 時，取不到值
            assertNull(defaultLocaleMap.get("conversationId"));
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

    @Test
    public void testConvertMap_numberKey() {
        // 準備引數：模擬 Oracle 返回的結果行
        List<Map<String, Object>> rows = Arrays.asList(buildRow(1024L, 3), buildRow(2048L, 5));

        // 呼叫：業務轉換為數字 key 的 Map
        Map<Long, Integer> result = CollectionUtils.convertMap(rows,
                row -> MapUtil.getLong(row, "conversationId"),
                row -> MapUtil.getInt(row, "count"));

        // 斷言：數字 key 的業務 Map 不受影響
        assertInstanceOf(HashMap.class, result);
        assertEquals(3, result.get(1024L));
        assertEquals(5, result.get(2048L));
    }

    private static Map<String, Object> buildRow(Long conversationId, Integer count) {
        CaseInsensitiveResultMap<Object> row = new CaseInsensitiveResultMap<>();
        row.put("CONVERSATIONID", conversationId);
        row.put("COUNT", count);
        return row;
    }

}
