package com.example.servicoauditor.application.ports.in.service;

public interface DlqAuditServicePort {
    void processMessage(String payload);
}