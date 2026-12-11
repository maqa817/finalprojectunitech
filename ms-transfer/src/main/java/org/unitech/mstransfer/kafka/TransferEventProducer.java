package org.unitech.mstransfer.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.unitech.mstransfer.domain.entity.Transfer;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransferEventProducer {

    public static final String TOPIC = "transfer-events";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void send(Transfer transfer, String type) {
        try {
            TransferEvent event = new TransferEvent(
                    UUID.randomUUID().toString(),
                    type,
                    transfer.getId(),
                    transfer.getUserId(),
                    transfer.getAmount(),
                    LocalDateTime.now().toString());

            String key = String.valueOf(transfer.getUserId());
            kafkaTemplate.send(TOPIC, key, objectMapper.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.warn("Kafka send failed for transfer {}: {}", transfer.getId(), error.getMessage());
                        } else {
                            log.info("Event {} sent: key={} partition={} offset={}", type, key,
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });
        } catch (Exception e) {
            log.warn("Kafka send failed for transfer {}: {}", transfer.getId(), e.getMessage());
        }
    }
}
