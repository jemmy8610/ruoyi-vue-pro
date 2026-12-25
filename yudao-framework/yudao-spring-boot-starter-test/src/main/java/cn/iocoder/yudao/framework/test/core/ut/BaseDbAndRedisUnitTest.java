package cn.iocoder.yudao.framework.test.core.ut;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.datasource.config.YudaoDataSourceAutoConfiguration;
import cn.iocoder.yudao.framework.mybatis.config.YudaoMybatisAutoConfiguration;
import cn.iocoder.yudao.framework.redis.config.YudaoRedisAutoConfiguration;
import cn.iocoder.yudao.framework.test.config.RedisTestConfiguration;
import cn.iocoder.yudao.framework.test.config.SqlInitializationTestConfiguration;
import com.alibaba.druid.spring.boot4.autoconfigure.DruidDataSourceAutoConfigure;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import org.redisson.spring.starter.RedissonAutoConfigurationV4;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

/**
 * 依賴記憶體 DB + Redis 的單元測試
 *
 * 相比 {@link BaseDbUnitTest} 來說，額外增加了記憶體 Redis
 *
 * @author 芋道原始碼
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, classes = BaseDbAndRedisUnitTest.Application.class)
@ActiveProfiles("unit-test") // 設定使用 application-unit-test 設定檔
@Sql(scripts = "/sql/clean.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD) // 每個單元測試結束後，清理 DB
public class BaseDbAndRedisUnitTest {

    @Import({
            // DB 配置類
            YudaoDataSourceAutoConfiguration.class, // 自己的 DB 配置類
            DataSourceAutoConfiguration.class, // Spring DB 自動配置類
            DataSourceTransactionManagerAutoConfiguration.class, // Spring 事務自動配置類
            DruidDataSourceAutoConfigure.class, // Druid 自動配置類
            SqlInitializationTestConfiguration.class, // SQL 初始化
            // MyBatis 配置類
            YudaoMybatisAutoConfiguration.class, // 自己的 MyBatis 配置類
            MybatisPlusAutoConfiguration.class, // MyBatis 的自動配置類

            // Redis 配置類
            RedisTestConfiguration.class, // Redis 測試配置類，用於啟動 RedisServer
            YudaoRedisAutoConfiguration.class, // 自己的 Redis 配置類
            DataRedisAutoConfiguration.class, // Spring Redis 自動配置類
            RedissonAutoConfigurationV4.class, // Redisson 自動配置類

            // 其它配置類
            SpringUtil.class
    })
    public static class Application {
    }

}
