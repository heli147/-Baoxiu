package com.example.service;

import com.example.entity.WorkOrder.Priority;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DispatchPolicy {
    private final JdbcTemplate jdbc;
    private final Timing defaults;
    final int criticalWarn;
    final int criticalEscalate;
    final int criticalArrival;
    final String emergencyPhone;

    public DispatchPolicy(JdbcTemplate jdbc,
                          @Value("${repair.dispatch.normal-seconds:7200}") int normalPool,
                          @Value("${repair.dispatch.urgent-seconds:1800}") int urgentPool,
                          @Value("${repair.dispatch.normal-confirm-seconds:600}") int normalConfirm,
                          @Value("${repair.dispatch.urgent-confirm-seconds:${repair.dispatch.confirm-seconds:300}}") int urgentConfirm,
                          @Value("${repair.dispatch.critical-confirm-seconds:120}") int criticalConfirm,
                          @Value("${repair.dispatch.normal-retry-seconds:600}") int normalRetry,
                          @Value("${repair.dispatch.urgent-retry-seconds:300}") int urgentRetry,
                          @Value("${repair.dispatch.critical-retry-seconds:60}") int criticalRetry,
                          @Value("${repair.dispatch.critical-warn-seconds:300}") int criticalWarn,
                          @Value("${repair.dispatch.critical-escalate-seconds:600}") int criticalEscalate,
                          @Value("${repair.dispatch.critical-arrival-seconds:1800}") int criticalArrival,
                          @Value("${repair.dispatch.emergency-phone:}") String emergencyPhone) {
        this.jdbc = jdbc;
        this.defaults = new Timing(Math.max(1, normalPool), Math.max(1, urgentPool), Math.max(1, normalConfirm),
            Math.max(1, urgentConfirm), Math.max(1, criticalConfirm), Math.max(1, normalRetry),
            Math.max(1, urgentRetry), Math.max(1, criticalRetry));
        this.criticalWarn = Math.max(1, criticalWarn);
        this.criticalEscalate = Math.max(this.criticalWarn, criticalEscalate);
        this.criticalArrival = Math.max(1, criticalArrival);
        this.emergencyPhone = emergencyPhone.strip();
    }

    public Timing current() {
        return jdbc.query("""
            SELECT normal_pool, urgent_pool, normal_confirm, urgent_confirm, critical_confirm,
                   normal_retry, urgent_retry, critical_retry
            FROM dispatch_policy WHERE id = 1
            """, (rs, row) -> new Timing(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4),
                rs.getInt(5), rs.getInt(6), rs.getInt(7), rs.getInt(8)))
            .stream().findFirst().orElse(defaults);
    }

    public Timing save(Timing timing) {
        jdbc.update("""
            INSERT INTO dispatch_policy (id, normal_pool, urgent_pool, normal_confirm, urgent_confirm,
                                         critical_confirm, normal_retry, urgent_retry, critical_retry)
            VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?) AS new
            ON DUPLICATE KEY UPDATE normal_pool=new.normal_pool, urgent_pool=new.urgent_pool,
                normal_confirm=new.normal_confirm, urgent_confirm=new.urgent_confirm,
                critical_confirm=new.critical_confirm, normal_retry=new.normal_retry,
                urgent_retry=new.urgent_retry, critical_retry=new.critical_retry
            """, timing.normalPool(), timing.urgentPool(), timing.normalConfirm(), timing.urgentConfirm(),
            timing.criticalConfirm(), timing.normalRetry(), timing.urgentRetry(), timing.criticalRetry());
        return timing;
    }

    public record Timing(@Min(1) @Max(86400) int normalPool, @Min(1) @Max(86400) int urgentPool,
                         @Min(1) @Max(3600) int normalConfirm, @Min(1) @Max(3600) int urgentConfirm,
                         @Min(1) @Max(3600) int criticalConfirm, @Min(1) @Max(3600) int normalRetry,
                         @Min(1) @Max(3600) int urgentRetry, @Min(1) @Max(3600) int criticalRetry) {
        int pool(Priority priority) {
            return priority == Priority.NORMAL ? normalPool : urgentPool;
        }

        int confirm(Priority priority) {
            return switch (priority) {
                case NORMAL -> normalConfirm;
                case URGENT -> urgentConfirm;
                case CRITICAL -> criticalConfirm;
            };
        }

        int retry(Priority priority) {
            return switch (priority) {
                case NORMAL -> normalRetry;
                case URGENT -> urgentRetry;
                case CRITICAL -> criticalRetry;
            };
        }
    }
}
