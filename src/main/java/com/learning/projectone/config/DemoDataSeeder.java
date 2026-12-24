package com.learning.projectone.config;

import com.learning.projectone.service.DemoSimulationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final AppProperties appProperties;
    private final DemoSimulationService demoSimulationService;

    public DemoDataSeeder(AppProperties appProperties, DemoSimulationService demoSimulationService) {
        this.appProperties = appProperties;
        this.demoSimulationService = demoSimulationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (appProperties.getDemo().isSeedOnStartup()) {
            log.info("FinWallet DEMO profile active — checking idempotent seed data...");
            demoSimulationService.seedInitialDemoDataIfEmpty();
        }
    }
}

