package cn.iocoder.yudao.framework.mybatis.core.query;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import lombok.Data;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LambdaQueryWrapperX} 的單元測試
 *
 * @author 芋道原始碼
 */
public class LambdaQueryWrapperXTest {

    @BeforeAll
    public static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), TestDO.class);
    }

    @Test
    public void testBetweenIfPresent_overlap() {
        // 呼叫，並斷言：空範圍不追加條件
        assertEquals("", new LambdaQueryWrapperX<TestDO>()
                .betweenIfPresent(TestDO::getStartTime, TestDO::getEndTime, null)
                .getSqlSegment());

        // 呼叫，並斷言：雙邊範圍使用閉區間重疊條件
        LocalDateTime beginTime = LocalDateTime.of(2026, 8, 1, 0, 0);
        LocalDateTime endTime = LocalDateTime.of(2026, 8, 31, 23, 59);
        String sqlSegment = new LambdaQueryWrapperX<TestDO>()
                .betweenIfPresent(TestDO::getStartTime, TestDO::getEndTime,
                        new LocalDateTime[]{beginTime, endTime})
                .getSqlSegment();
        assertTrue(sqlSegment.contains("start_time <="));
        assertTrue(sqlSegment.contains("end_time >="));

        // 呼叫，並斷言：單邊範圍只追加對應的重疊邊界
        sqlSegment = new LambdaQueryWrapperX<TestDO>()
                .betweenIfPresent(TestDO::getStartTime, TestDO::getEndTime,
                        new LocalDateTime[]{beginTime})
                .getSqlSegment();
        assertTrue(sqlSegment.contains("end_time >="));
        sqlSegment = new LambdaQueryWrapperX<TestDO>()
                .betweenIfPresent(TestDO::getStartTime, TestDO::getEndTime,
                        new LocalDateTime[]{null, endTime})
                .getSqlSegment();
        assertTrue(sqlSegment.contains("start_time <="));
    }

    @Data
    @TableName("test_data")
    private static class TestDO {

        private LocalDateTime startTime;
        private LocalDateTime endTime;

    }

}
