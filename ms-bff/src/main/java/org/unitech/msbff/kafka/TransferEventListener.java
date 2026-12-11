package org.unitech.msbff.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.unitech.msbff.service.DashboardService;

import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransferEventListener {

    private final ObjectMapper objectMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final DashboardService dashboardService;

    @KafkaListener(topics = "transfer-events", groupId = "bff-cache")
    public void onTransferEvent(ConsumerRecord<String, String> record, Acknowledgment ack) throws Exception {
        JsonNode event = objectMapper.readTree(record.value());
        String eventId = event.get("eventId").asText();
        String type = event.get("type").asText();
        long userId = event.get("userId").asLong();
        String processedKey = "processed-event:" + eventId;

        log.info("Received {} partition={} offset={} key={} transferId={}",
                type, record.partition(), record.offset(), record.key(), event.get("transferId").asText());

        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(processedKey))) {
            log.info("Event {} already processed, skipped", eventId);
            ack.acknowledge();
            return;
        }

        if (type.equals("TRANSFER_COMPLETED") || type.equals("TRANSFER_COMPENSATED")) {
            dashboardService.clearUserCache(userId);
            log.info("Dashboard cache cleared for user {}", userId);
        }

        stringRedisTemplate.opsForValue().set(processedKey, "1", Duration.ofDays(1));
        ack.acknowledge();
    }
}
