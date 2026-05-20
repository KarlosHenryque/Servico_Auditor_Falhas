package com.example.servicoauditor.application.services;

import com.example.servicoauditor.application.ports.in.service.DlqAuditServicePort;
import com.example.servicoauditor.application.ports.out.persistence.AuditErrorRepositoryPort;
import com.example.servicoauditor.core.domain.bo.AuditErrorBO;
import com.example.servicoauditor.core.domain.enums.SeverityEnum;
import com.example.servicoauditor.core.domain.enums.StatusEnum;
import com.example.servicoauditor.infrastructure.adapters.in.sqs.dto.OrderEventDTO;
import com.example.servicoauditor.infrastructure.adapters.in.sqs.dto.OrderItemDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DlqAuditService implements DlqAuditServicePort {

    private final AuditErrorRepositoryPort repositoryPort;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void processMessage(String payload) {

        OrderEventDTO event = null;

        try {

            event = objectMapper.readValue(payload, OrderEventDTO.class);

            int total = event.getOrderItems()
                    .stream()
                    .mapToInt(OrderItemDTO::getAmount)
                    .sum();

            SeverityEnum severity = calculateSeverity(total);

            AuditErrorBO auditErrorBO =
                    AuditErrorBO.builder()
                            .errorId(UUID.randomUUID())
                            .queueName(event.getOrigin())
                            .payload(payload)
                            .timestamp(LocalDateTime.now(ZoneId.of("America/Sao_Paulo")))
                            .status(StatusEnum.PENDING_ANALYSIS)
                            .severity(severity)
                            .build();

            repositoryPort.save(auditErrorBO);

            log.info(
                    "Mensagem salva com sucesso no banco de auditoria. ErrorID: {}, Severidade: {}, Origin: {}",
                    auditErrorBO.getErrorId(),
                    severity,
                    event.getOrigin()
            );

        } catch (Exception e) {

            log.error("Erro ao processar mensagem da DLQ", e);

            saveErrorMessage(
                    payload,
                    e,
                    event != null ? event.getOrigin() : "UNKNOWN"
            );
        }
    }

    private SeverityEnum calculateSeverity(int total) {

        if (total > 100) {
            return SeverityEnum.HIGH;
        }

        if (total >= 50) {
            return SeverityEnum.MEDIUM;
        }

        return SeverityEnum.LOW;
    }

    private void saveErrorMessage(String payload, Exception e, String queueName) {

        try {

            AuditErrorBO auditErrorBO =
                    AuditErrorBO.builder()
                            .errorId(UUID.randomUUID())
                            .queueName(queueName)
                            .payload(payload)
                            .timestamp(LocalDateTime.now(ZoneId.of("America/Sao_Paulo")))
                            .status(StatusEnum.ERROR)
                            .severity(SeverityEnum.HIGH)
                            .build();

            repositoryPort.save(auditErrorBO);

            log.warn(
                    "Erro ao processar mensagem: {}. Salvo com status ERROR",
                    e.getMessage()
            );

        } catch (Exception ex) {

            log.error(
                    "Erro crítico ao salvar mensagem de erro no banco: {}",
                    ex.getMessage(),
                    ex
            );
        }
    }
}