package cn.iocoder.yudao.framework.test.config;

import com.github.fppt.jedismock.RedisServer;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.io.IOException;

/**
 * Redis 測試 Configuration，主要實現內嵌 Redis 的啟動
 *
 * @author 芋道原始碼
 */
@Configuration(proxyBeanMethods = false)
@Lazy(false) // 禁止延遲載入
@EnableConfigurationProperties(DataRedisProperties.class)
public class RedisTestConfiguration {

    /**
     * 建立模擬的 Redis Server 伺服器
     */
    @Bean
    public RedisServer redisServer(DataRedisProperties properties) throws IOException {
        RedisServer redisServer = new RedisServer(properties.getPort());
        // 一次執行多個單元測試時，貌似建立多個 spring 容器，導致不進行 stop。這樣，就導致埠被佔用，無法啟動。。。
        try {
            redisServer.start();
        } catch (Exception ignore) {}
        return redisServer;
    }

}
