package cn.iocoder.yudao.framework.common.util.collection;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link CollectionUtils} 的單元測試
 */
public class CollectionUtilsTest {

    @Test
    public void testAddIfNotBlank() {
        // 準備引數
        List<String> values = new ArrayList<>();

        // 呼叫
        CollectionUtils.addIfNotBlank(values, "a", null, "", " ", "b");

        // 斷言
        assertEquals(Arrays.asList("a", "b"), values);
    }

    @Test
    public void testConvertMultiMapWithLinkedHashMap() {
        // 準備引數
        List<String> values = Arrays.asList("b1", "a1", "b2");

        // 呼叫
        Map<String, List<String>> result = CollectionUtils.convertMultiMap(
                values, value -> value.substring(0, 1),
                value -> value, LinkedHashMap::new);

        // 斷言
        assertEquals(Arrays.asList("b", "a"), new ArrayList<>(result.keySet()));
        assertEquals(Arrays.asList("b1", "b2"), result.get("b"));
    }

    @Data
    @AllArgsConstructor
    private static class Dog {

        private Integer id;
        private String name;
        private String code;

    }

    @Test
    public void testSum() {
        assertEquals(6L, CollectionUtils.sum(Arrays.asList(1L, 2L, 3L), Long::longValue));
        assertEquals(0L, CollectionUtils.sum(Collections.<Long>emptyList(), Long::longValue));
    }

    @Test
    public void testCount() {
        assertEquals(2L, CollectionUtils.count(Arrays.asList(1, 2, 3, 4), value -> value % 2 == 0));
        assertEquals(0L, CollectionUtils.count(Collections.emptyList(), value -> true));
    }

    @Test
    public void testDistinctCount() {
        assertEquals(3L, CollectionUtils.distinctCount(Arrays.asList("a", "b", "a", "c"), value -> value));
        assertEquals(0L, CollectionUtils.distinctCount(Collections.emptyList(), value -> value));
    }

    @Test
    public void testConvertSet_withSupplier() {
        // 呼叫，並斷言：按指定 Set 型別完成轉換、去重和排序
        TreeSet<Integer> result = CollectionUtils.convertSetBySupplier(
                Arrays.asList("3", "1", null, "3", "2"),
                value -> value == null ? null : Integer.valueOf(value), TreeSet::new);
        assertEquals(Arrays.asList(1, 2, 3), Arrays.asList(result.toArray(new Integer[0])));

        // 呼叫，並斷言：空集合仍返回指定 Set 型別
        result = CollectionUtils.convertSetBySupplier(Collections.<String>emptyList(),
                Integer::valueOf, TreeSet::new);
        assertEquals(TreeSet.class, result.getClass());
    }

    @Test
    public void testDiffList() {
        // 準備引數
        Collection<Dog> oldList = Arrays.asList(
                new Dog(1, "花花", "hh"),
                new Dog(2, "旺財", "wc")
        );
        Collection<Dog> newList = Arrays.asList(
                new Dog(null, "花花2", "hh"),
                new Dog(null, "小白", "xb")
        );
        BiFunction<Dog, Dog, Boolean> sameFunc = (oldObj, newObj) -> {
            boolean same = oldObj.getCode().equals(newObj.getCode());
            // 如果相等的情況下，需要設定下 id，後續好更新
            if (same) {
                newObj.setId(oldObj.getId());
            }
            return same;
        };

        // 呼叫
        List<List<Dog>> result = CollectionUtils.diffList(oldList, newList, sameFunc);
        // 斷言
        assertEquals(3, result.size());
        // 斷言 create
        assertEquals(1, result.get(0).size());
        assertEquals(new Dog(null, "小白", "xb"), result.get(0).get(0));
        // 斷言 update
        assertEquals(1, result.get(1).size());
        assertEquals(new Dog(1, "花花2", "hh"), result.get(1).get(0));
        // 斷言 delete
        assertEquals(1, result.get(2).size());
        assertEquals(new Dog(2, "旺財", "wc"), result.get(2).get(0));
    }

    @Test
    public void testConvertPage_nullOrEmpty() {
        // 呼叫，並斷言：null 返回 null
        assertNull(CollectionUtils.convertPage(null, Dog::getName));
        // 呼叫，並斷言：列表為空時保留 total
        PageResult<String> result = CollectionUtils.convertPage(
                new PageResult<>(Collections.<Dog>emptyList(), 10L), Dog::getName);
        assertEquals(10L, result.getTotal());
        assertEquals(Collections.emptyList(), result.getList());
    }

}
