package cn.iocoder.yudao.framework.test.core.ut;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.redis.config.YudaoRedisAutoConfiguration;
import cn.iocoder.yudao.framework.test.config.RedisTestConfiguration;
import org.redisson.spring.starter.RedissonAutoConfigurationV4;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * 依賴記憶體 Redis 的單元測試
 *
 * 相比 {@link BaseDbUnitTest} 來說，從記憶體 DB 改成了記憶體 Redis
 *
 * @author 芋道原始碼
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, classes = BaseRedisUnitTest.Application.class)
@ActiveProfiles("unit-test") // 設定使用 application-unit-test 設定檔
public class BaseRedisUnitTest {

    @Import({
            // Redis 配置類
            RedisTestConfiguration.class, // Redis 測試配置類，用於啟動 RedisServer
            DataRedisAutoConfiguration.class, // Spring Redis 自動配置類
            YudaoRedisAutoConfiguration.class, // 自己的 Redis 配置類
            RedissonAutoConfigurationV4.class, // Redisson 自動配置類

            // 其它配置類
            SpringUtil.class
    })
    public static class Application {
    }

}
