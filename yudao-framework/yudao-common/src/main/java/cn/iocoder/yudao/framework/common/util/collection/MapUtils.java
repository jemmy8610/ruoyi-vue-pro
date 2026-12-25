package cn.iocoder.yudao.framework.common.util.collection;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.core.KeyValue;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Map 工具類
 *
 * @author 芋道原始碼
 */
public class MapUtils {

    /**
     * 從雜湊表表中，獲得 keys 對應的所有 value 陣列
     *
     * @param multimap 雜湊表
     * @param keys keys
     * @return value 陣列
     */
    public static <K, V> List<V> getList(Multimap<K, V> multimap, Collection<K> keys) {
        List<V> result = new ArrayList<>();
        keys.forEach(k -> {
            Collection<V> values = multimap.get(k);
            if (CollectionUtil.isEmpty(values)) {
                return;
            }
            result.addAll(values);
        });
        return result;
    }

    /**
     * 從雜湊表查詢到 key 對應的 value，然後進一步處理
     * key 為 null 時, 不處理
     * 注意，如果查詢到的 value 為 null 時，不進行處理
     *
     * @param map 雜湊表
     * @param key key
     * @param consumer 進一步處理的邏輯
     */
    public static <K, V> void findAndThen(Map<K, V> map, K key, Consumer<V> consumer) {
        if (ObjUtil.isNull(key) || CollUtil.isEmpty(map)) {
            return;
        }
        V value = map.get(key);
        if (value == null) {
            return;
        }
        consumer.accept(value);
    }

    public static <K, V> Map<K, V> convertMap(List<KeyValue<K, V>> keyValues) {
        Map<K, V> map = Maps.newLinkedHashMapWithExpectedSize(keyValues.size());
        keyValues.forEach(keyValue -> map.put(keyValue.getKey(), keyValue.getValue()));
        return map;
    }

    /**
     * 從 Map 中取得 BigDecimal 值
     *
     * @param map Map 資料來源
     * @param key 鍵名
     * @return BigDecimal 值，解析失敗或值為 null 時返回 null
     */
    public static BigDecimal getBigDecimal(Map<String, ?> map, String key) {
        return getBigDecimal(map, key, null);
    }

    /**
     * 從 Map 中取得 BigDecimal 值
     *
     * @param map          Map 資料來源
     * @param key          鍵名
     * @param defaultValue 預設值
     * @return BigDecimal 值，解析失敗或值為 null 時返回預設值
     */
    public static BigDecimal getBigDecimal(Map<String, ?> map, String key, BigDecimal defaultValue) {
        if (map == null) {
            return defaultValue;
        }
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        if (value instanceof String) {
            try {
                return new BigDecimal((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

}
