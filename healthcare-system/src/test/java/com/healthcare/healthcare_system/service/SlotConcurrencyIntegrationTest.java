package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.Patient;
import com.healthcare.healthcare_system.entity.Slot;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.repository.AppointmentRepository;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.PatientRepository;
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
    private AppointmentService appointmentService;

    @Autowired
    private SlotRepository slotRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private UserRepository userRepository;

    private Slot testSlot;
    private Doctor testDoctor;
    private Patient testPatient;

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
        testDoctor = doctorRepository.save(doctor);

        User pUser = new User();
        pUser.setName("Patient Concurrency");
        pUser.setEmail("pat.concurrency." + System.nanoTime() + "@healthcare.com");
        pUser.setPassword("securePassword123");
        pUser.setRole("PATIENT");
        pUser = userRepository.save(pUser);

        Patient patient = new Patient();
        patient.setName("Patient Concurrency");
        patient.setUser(pUser);
        testPatient = patientRepository.save(patient);

        Slot slot = new Slot();
        slot.setDoctor(testDoctor);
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

    @Test
    @DisplayName("Assert exactly 1 of 16 concurrent bookAppointment requests succeeds on the same slot")
    public void testConcurrentDirectBookings() throws InterruptedException {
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
                    startLatch.await();
                    appointmentService.bookAppointment(
                            testPatient.getId(),
                            testDoctor.getDoctorId(),
                            testSlot.getSlotId(),
                            "Concurrent check",
                            null
                    );
                    successCount.incrementAndGet();
                } catch (ResponseStatusException ex) {
                    if (ex.getStatusCode().value() == 409) {
                        conflictCount.incrementAndGet();
                    }
                } catch (Exception ex) {
                    // Unexpected exception
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        boolean finished = finishLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertEquals(true, finished, "All threads should complete within timeout");
        assertEquals(1, successCount.get(), "Exactly one concurrent booking must succeed");
        assertEquals(threadCount - 1, conflictCount.get(), "All other concurrent bookings must fail with HTTP 409 Conflict");

        long bookedAppointmentsForSlot = appointmentRepository.findAll().stream()
                .filter(a -> a.getSlot() != null && testSlot.getSlotId().equals(a.getSlot().getSlotId()))
                .count();
        assertEquals(1L, bookedAppointmentsForSlot, "Only one Appointment row should exist for the slot");
    }
}
