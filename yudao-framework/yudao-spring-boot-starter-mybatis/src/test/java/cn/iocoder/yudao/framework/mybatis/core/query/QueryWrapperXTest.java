package cn.iocoder.yudao.framework.mybatis.core.query;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link QueryWrapperX} 的單元測試
 *
 * @author 芋道原始碼
 */
public class QueryWrapperXTest {

    @Test
    public void testBetweenIfPresent_array() {
        // 呼叫，並斷言：空範圍不追加條件
        assertEquals("", new QueryWrapperX<>().betweenIfPresent("create_time", (Object[]) null).getSqlSegment());
        assertEquals("", new QueryWrapperX<>().betweenIfPresent("create_time", new Object[0]).getSqlSegment());

        // 呼叫，並斷言：單邊範圍安全降級為大於等於或小於等於
        assertTrue(new QueryWrapperX<>().betweenIfPresent("create_time", new Object[]{1})
                .getSqlSegment().contains("create_time >="));
        assertTrue(new QueryWrapperX<>().betweenIfPresent("create_time", new Object[]{null, 2})
                .getSqlSegment().contains("create_time <="));

        // 呼叫，並斷言：雙邊範圍使用左右閉合的 BETWEEN
        assertTrue(new QueryWrapperX<>().betweenIfPresent("create_time", new Object[]{1, 2})
                .getSqlSegment().contains("create_time BETWEEN"));
    }

}
