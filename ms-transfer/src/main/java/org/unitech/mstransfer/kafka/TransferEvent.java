package org.unitech.mstransfer.kafka;

import java.math.BigDecimal;

public record TransferEvent(
        String eventId,
        String type,
        Long transferId,
        Long userId,
        BigDecimal amount,
        String occurredAt
) {
}
