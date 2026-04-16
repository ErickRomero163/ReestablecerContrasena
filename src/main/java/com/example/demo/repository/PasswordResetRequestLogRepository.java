package com.example.demo.repository;

import com.example.demo.entity.PasswordResetRequestLog;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface PasswordResetRequestLogRepository extends JpaRepository<PasswordResetRequestLog, Long> {

    @Query("""
        select count(r) from PasswordResetRequestLog r
        where r.emailNormalized = :email
          and r.ip = :ip
          and r.createdAt >= :since
    """)
    long countRecent(@Param("email") String email,
                     @Param("ip") String ip,
                     @Param("since") Instant since);
}