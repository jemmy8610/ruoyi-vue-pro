package cn.iocoder.yudao.framework.redis.config;

import org.redisson.spring.starter.RedissonAutoConfigurationV4;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;

/**
 * Redis 配置類
 */
@AutoConfiguration(before = RedissonAutoConfigurationV4.class) // 目的：使用自己定義的 RedisTemplate Bean
public class YudaoRedisAutoConfiguration {

    /**
     * 建立 RedisTemplate Bean，使用 JSON 序列化方式
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        // 建立 RedisTemplate 物件
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        // 設定 RedisConnection 工廠。😈 它就是實現多種 Java Redis 客戶端接入的秘密工廠。感興趣的胖友，可以自己去擼下。
        template.setConnectionFactory(factory);
        // 使用 String 序列化方式，序列化 KEY 。
        template.setKeySerializer(RedisSerializer.string());
        template.setHashKeySerializer(RedisSerializer.string());
        // 使用 JSON 序列化方式，序列化 VALUE
        RedisSerializer<?> redisSerializer = buildRedisSerializer();
        template.setValueSerializer(redisSerializer);
        template.setHashValueSerializer(redisSerializer);
        return template;
    }

    @SuppressWarnings("UnnecessaryLocalVariable")
    public static RedisSerializer<?> buildRedisSerializer() {
        RedisSerializer<Object> json = RedisSerializer.json();
        // 特殊：spring boot 4.x 無需解決 LocalDateTime 的序列化
        // 原因：Spring Data Redis 4 使用 Jackson 3，RedisSerializer.json() 已支援 Java Time 型別
        return json;
    }

}
