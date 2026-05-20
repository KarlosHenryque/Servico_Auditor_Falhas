package com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.entity;

import com.example.servicoauditor.core.domain.enums.SeverityEnum;
import com.example.servicoauditor.core.domain.enums.StatusEnum;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "audit_error")
@Data
public class AuditErrorEntity {

    @Id
    private UUID errorId;

    private String queueName;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    private StatusEnum status;

    @Enumerated(EnumType.STRING)
    private SeverityEnum severity;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(nullable = false, columnDefinition = "TIMESTAMP(0)")
    private LocalDateTime timestamp;
}