package org.unitech.mstransfer.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.unitech.mstransfer.kafka.TransferEventProducer;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic transferEventsTopic() {
        return TopicBuilder.name(TransferEventProducer.TOPIC)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
