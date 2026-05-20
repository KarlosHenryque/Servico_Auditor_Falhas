package com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.repository;

import com.example.servicoauditor.application.ports.out.persistence.AuditErrorRepositoryPort;
import com.example.servicoauditor.core.domain.bo.AuditErrorBO;
import com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.jpa.AuditErrorJpaRepository;
import com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.mapper.AuditErrorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AuditErrorRepositoryAdapter
        implements AuditErrorRepositoryPort {

    private final AuditErrorJpaRepository repository;

    @Override
    public void save(AuditErrorBO auditErrorBO) {

        repository.save(
                AuditErrorMapper.toEntity(auditErrorBO)
        );
    }
}