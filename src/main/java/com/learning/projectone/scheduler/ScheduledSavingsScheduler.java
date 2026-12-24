package com.learning.projectone.scheduler;

import com.learning.projectone.service.SavingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ScheduledSavingsScheduler {

    private static final Logger log = LoggerFactory.getLogger(ScheduledSavingsScheduler.class);
    private final SavingsService savingsService;

    public ScheduledSavingsScheduler(SavingsService savingsService) {
        this.savingsService = savingsService;
    }

    @Scheduled(fixedDelayString = "${finwallet.scheduler.savings-interval-ms:60000}")
    public void processDueSavingsRules() {
        int count = savingsService.runDueScheduledSavings();
        if (count > 0) {
            log.info("Executed {} scheduled micro-savings rules", count);
        }
    }
}

