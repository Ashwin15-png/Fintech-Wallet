package com.learning.projectone.scheduler;

import com.learning.projectone.service.RecurringPaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RecurringPaymentScheduler {

    private static final Logger log = LoggerFactory.getLogger(RecurringPaymentScheduler.class);
    private final RecurringPaymentService recurringPaymentService;

    public RecurringPaymentScheduler(RecurringPaymentService recurringPaymentService) {
        this.recurringPaymentService = recurringPaymentService;
    }

    @Scheduled(fixedDelayString = "${finwallet.scheduler.recurring-interval-ms:60000}")
    public void processDueRecurringBills() {
        int count = recurringPaymentService.runDueRecurringPayments();
        if (count > 0) {
            log.info("Executed {} due recurring payments", count);
        }
    }
}

