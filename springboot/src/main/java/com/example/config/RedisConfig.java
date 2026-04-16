package com.example.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

@Configuration // 表示这是一个配置类，替代XML配置文件
@EnableCaching // 启用Spring的缓存支持
public class RedisConfig {

    @Bean // 将方法的返回值注册为Spring容器中的一个Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>(); // 创建一个新的RedisTemplate实例
        template.setConnectionFactory(redisConnectionFactory); // 设置Redis连接工厂
        template.setKeySerializer(new StringRedisSerializer()); // 设置键的序列化器
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer()); // 设置值的序列化器
        return template; // 返回配置好的RedisTemplate实例
    }

    @Bean // 将方法的返回值注册为Spring容器中的一个Bean
    public CacheManager cacheManager(RedisConnectionFactory redisConnectionFactory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig() // 创建默认的Redis缓存配置
                .entryTtl(Duration.ofHours(1)) // 设置缓存的有效期为1小时
                .disableCachingNullValues() // 禁用缓存空值
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer())) // 设置键的序列化器
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer())); // 设置值的序列化器
        return RedisCacheManager.builder(redisConnectionFactory) // 使用Redis连接工厂创建RedisCacheManager
                .cacheDefaults(config) // 设置默认的缓存配置
                .build(); // 构建RedisCacheManager实例
    }

    @Bean // 将方法的返回值注册为Spring容器中的一个Bean
    public KeyGenerator keyGenerator() {
        return (target, method, params) -> { // 实现KeyGenerator接口的generate方法
            StringBuilder sb = new StringBuilder(); // 创建一个StringBuilder实例
            sb.append(target.getClass().getName()); // 追加目标对象的类名
            sb.append(method.getName()); // 追加方法名
            for (Object param : params) { // 遍历参数并追加到StringBuilder
                sb.append(param.toString()); // 追加参数的字符串表示
            }
            return sb.toString(); // 返回生成的键
        };
    }
}