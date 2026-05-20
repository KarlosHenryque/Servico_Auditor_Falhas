package com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.mapper;

import com.example.servicoauditor.core.domain.bo.AuditErrorBO;
import com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.entity.AuditErrorEntity;

public class AuditErrorMapper {

    public static AuditErrorEntity toEntity(AuditErrorBO bo) {

        AuditErrorEntity entity = new AuditErrorEntity();

        entity.setErrorId(bo.getErrorId());
        entity.setQueueName(bo.getQueueName());
        entity.setPayload(bo.getPayload());
        entity.setStatus(bo.getStatus());
        entity.setSeverity(bo.getSeverity());
        entity.setTimestamp(bo.getTimestamp());

        return entity;
    }
}