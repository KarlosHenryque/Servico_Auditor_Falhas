package com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.jpa;

import com.example.servicoauditor.infrastructure.adapters.out.persistence.h2.entity.AuditErrorEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditErrorJpaRepository
        extends JpaRepository<AuditErrorEntity, UUID> {
}