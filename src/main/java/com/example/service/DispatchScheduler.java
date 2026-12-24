package com.example.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DispatchScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(DispatchScheduler.class);
    private final DispatchService dispatch;

    public DispatchScheduler(DispatchService dispatch) {
        this.dispatch = dispatch;
    }

    @Scheduled(fixedDelayString = "${repair.dispatch.poll-ms:5000}")
    public void processPending() {
        for (var order : dispatch.dueOrders()) {
            try {
                dispatch.processDue(order.id);
            } catch (RuntimeException error) {
                LOG.warn("工单 {} 调度失败，下轮重试", order.id, error);
            }
        }
        for (var order : dispatch.retryableManualOrders()) {
            try {
                dispatch.retryManual(order.id);
            } catch (RuntimeException error) {
                LOG.warn("工单 {} 暂未恢复自动调度，下轮重试", order.id, error);
            }
        }
    }
}
