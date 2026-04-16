package com.example.demo.repository;

import com.example.demo.entity.AuditSecurityEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditSecurityEventRepository extends JpaRepository<AuditSecurityEvent, Long> {
}