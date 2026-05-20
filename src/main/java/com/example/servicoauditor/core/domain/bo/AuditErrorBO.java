package com.example.servicoauditor.core.domain.bo;

import com.example.servicoauditor.core.domain.enums.SeverityEnum;
import com.example.servicoauditor.core.domain.enums.StatusEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AuditErrorBO {

    private UUID errorId;
    private String queueName;
    private String payload;
    private StatusEnum status;
    private SeverityEnum severity;
    private LocalDateTime timestamp;
}