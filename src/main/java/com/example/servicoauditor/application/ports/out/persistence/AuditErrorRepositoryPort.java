package com.example.servicoauditor.application.ports.out.persistence;

import com.example.servicoauditor.core.domain.bo.AuditErrorBO;

public interface AuditErrorRepositoryPort {
    void save(AuditErrorBO auditErrorBO);
}