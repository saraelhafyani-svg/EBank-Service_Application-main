package com.example.creditservice;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {
    static final String TOPIC = "credit-events";

    /** Created at startup if missing. Events of one credit share a key, so they stay in order. */
    @Bean
    NewTopic creditEvents() { return TopicBuilder.name(TOPIC).partitions(3).replicas(1).build(); }
}
