package com.repl4y.global.config;

import com.repl4y.domain.fortune.sse.FortuneSsePublisher;
import com.repl4y.domain.fortune.sse.FortuneSseSubscriber;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
// SSE 전달용 Redis 채널 구독
public class RedisPubSubConfig {

    @Bean
    public RedisMessageListenerContainer fortuneSseListenerContainer(RedisConnectionFactory connectionFactory,
                                                                     FortuneSseSubscriber subscriber) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(subscriber, new ChannelTopic(FortuneSsePublisher.CHANNEL));
        return container;
    }
}
