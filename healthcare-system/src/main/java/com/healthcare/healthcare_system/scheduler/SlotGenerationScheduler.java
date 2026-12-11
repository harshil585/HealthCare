package com.healthcare.healthcare_system.scheduler;

import com.healthcare.healthcare_system.service.SlotService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SlotGenerationScheduler {

    private static final Logger log = LoggerFactory.getLogger(SlotGenerationScheduler.class);
    private static final int ROLLING_WINDOW_DAYS = 30;

    @Autowired
    private SlotService slotService;

    // Catch up rolling 30-day slots whenever the application starts
    @EventListener(ApplicationReadyEvent.class)
    public void ensureRollingSlotsOnStartup() {
        try {
            int created = slotService.ensureRollingWindowSlotsForAllActiveDoctors(ROLLING_WINDOW_DAYS);
            if (created > 0) {
                log.info("Startup rolling slot sync generated {} upcoming slots across active doctors ({}-day window).",
                        created, ROLLING_WINDOW_DAYS);
            }
        } catch (Exception ex) {
            log.warn("Startup rolling slot sync encountered an issue: {}", ex.getMessage());
        }
    }

    // Runs every night at midnight (00:00) to maintain a full rolling 30-day window
    @Scheduled(cron = "0 0 0 * * ?")
    public void runDailySlotPopulator() {
        int created = slotService.ensureRollingWindowSlotsForAllActiveDoctors(ROLLING_WINDOW_DAYS);
        log.info("Daily midnight rolling slot job generated {} upcoming slots ({}-day window).", created, ROLLING_WINDOW_DAYS);
    }
}
