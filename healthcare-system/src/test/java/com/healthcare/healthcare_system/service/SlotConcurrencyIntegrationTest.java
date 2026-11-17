package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.Slot;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.SlotRepository;
import com.healthcare.healthcare_system.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
public class SlotConcurrencyIntegrationTest {

    @Autowired
    private SlotService slotService;

    @Autowired
    private SlotRepository slotRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private UserRepository userRepository;

    private Slot testSlot;

    @BeforeEach
    public void setUp() {
        User user = new User();
        user.setName("Dr. Concurrency");
        user.setEmail("dr.concurrency." + System.currentTimeMillis() + "@healthcare.com");
        user.setPassword("securePassword123");
        user.setRole("DOCTOR");
        user = userRepository.save(user);

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setStatus(Doctor.Status.APPROVED);
        doctor.setExperienceYears(10);
        doctor = doctorRepository.save(doctor);

        Slot slot = new Slot();
        slot.setDoctor(doctor);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(10, 0));
        slot.setEndTime(LocalTime.of(10, 30));
        slot.setIsBooked(false);
        testSlot = slotRepository.save(slot);
    }

    @Test
    @DisplayName("Assert exactly 1 of 16 concurrent reserve requests succeeds on the same slot")
    public void testConcurrentSlotReservations() throws InterruptedException {
        int threadCount = 16;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch finishLatch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    // Wait for all threads to be ready to maximize race contention
                    startLatch.await();
                    slotService.reserveSlot(testSlot.getSlotId());
                    successCount.incrementAndGet();
                } catch (ResponseStatusException ex) {
                    if (ex.getStatusCode().value() == 409) {
                        conflictCount.incrementAndGet();
                    }
                } catch (Exception ex) {
                    // Any unexpected exception
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        // Release all threads simultaneously
        startLatch.countDown();

        boolean finished = finishLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertEquals(true, finished, "All threads should complete within timeout");
        assertEquals(1, successCount.get(), "Exactly one concurrent thread must succeed in acquiring the reservation");
        assertEquals(threadCount - 1, conflictCount.get(), "All other concurrent attempts must fail fast with HTTP 409 Conflict");

        Slot updated = slotRepository.findById(testSlot.getSlotId()).orElse(null);
        assertNotNull(updated);
        assertNotNull(updated.getReservedUntil());
    }
}
