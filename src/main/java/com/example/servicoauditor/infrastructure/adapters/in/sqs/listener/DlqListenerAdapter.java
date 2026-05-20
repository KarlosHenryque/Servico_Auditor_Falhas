package com.example.servicoauditor.infrastructure.adapters.in.sqs.listener;

import com.example.servicoauditor.application.ports.in.service.DlqAuditServicePort;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DlqListenerAdapter {

    private final DlqAuditServicePort servicePort;

    @SqsListener("${queue.dlq}")
    public void receiveMessageFromDlq(@Payload String message) {

        log.info("Mensagem recebida da DLQ: processando auditoria");

        try {
            servicePort.processMessage(message);
            log.info("Mensagem processada e persistida com sucesso");
        } catch (Exception e) {
            log.error("Erro ao processar mensagem da DLQ. Detalhes: {}", e.getMessage(), e);
        }
    }
}