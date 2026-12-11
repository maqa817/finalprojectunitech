package org.unitech.msaccount.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "processed_operations")
@AllArgsConstructor
@NoArgsConstructor
public class ProcessedOperation {

    @Id
    @Column(name = "operation_id")
    private String operationId;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;
}
