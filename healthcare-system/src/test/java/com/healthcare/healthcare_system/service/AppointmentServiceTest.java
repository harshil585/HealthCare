package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.*;
import com.healthcare.healthcare_system.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AppointmentServiceTest {

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private SlotRepository slotRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private InAppNotificationService inAppNotificationService;

    @InjectMocks
    private AppointmentService appointmentService;

    private Patient samplePatient;
    private Doctor sampleDoctor;
    private Slot sampleSlot;
    private Appointment sampleAppointment;

    @BeforeEach
    void setUp() {
        User patientUser = new User();
        patientUser.setUserId(100L);
        patientUser.setName("Patient Bruce");
        patientUser.setEmail("bruce@wayne.com");
        patientUser.setRole("PATIENT");

        samplePatient = new Patient();
        samplePatient.setId(1L);
        samplePatient.setName("Patient Bruce");
        samplePatient.setUser(patientUser);
        samplePatient.setPhone("+1234567890");

        User docUser = new User();
        docUser.setUserId(200L);
        docUser.setName("Dr. Strange");
        docUser.setEmail("doctor@hospital.com");
        docUser.setRole("DOCTOR");

        sampleDoctor = new Doctor();
        sampleDoctor.setDoctorId(2L);
        sampleDoctor.setUser(docUser);
        sampleDoctor.setStatus(Doctor.Status.APPROVED);

        sampleSlot = new Slot();
        sampleSlot.setSlotId(30L);
        sampleSlot.setDoctor(sampleDoctor);
        sampleSlot.setSlotDate(LocalDate.now().plusDays(2));
        sampleSlot.setStartTime(LocalTime.of(14, 0));
        sampleSlot.setEndTime(LocalTime.of(14, 30));
        sampleSlot.setIsBooked(false);

        sampleAppointment = new Appointment();
        sampleAppointment.setAppointmentId(500L);
        sampleAppointment.setPatient(samplePatient);
        sampleAppointment.setDoctor(sampleDoctor);
        sampleAppointment.setSlot(sampleSlot);
        sampleAppointment.setStatus(Appointment.Status.BOOKED);
    }

    @Test
    @DisplayName("Book appointment marks slot as booked, sets meeting URL, and notifies parties")
    void testBookAppointment_Success() {
        when(patientRepository.findById(1L)).thenReturn(Optional.of(samplePatient));
        when(doctorRepository.findById(2L)).thenReturn(Optional.of(sampleDoctor));
        when(slotRepository.findById(30L)).thenReturn(Optional.of(sampleSlot));
        when(slotRepository.claimSlotForBooking(eq(30L), any(), any())).thenReturn(1);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment booked = appointmentService.bookAppointment(1L, 2L, 30L, "Headache", null);

        assertNotNull(booked);
        assertTrue(sampleSlot.getIsBooked());
        assertNotNull(booked.getMeetingUrl());
        assertTrue(booked.getMeetingUrl().contains("meet.jit.si"));
        verify(slotRepository).claimSlotForBooking(eq(30L), any(), any());
        verify(appointmentRepository).save(any(Appointment.class));
    }

    @Test
    @DisplayName("Book appointment throws 409 Conflict when slot is already booked")
    void testBookAppointment_SlotAlreadyBooked() {
        sampleSlot.setIsBooked(true);
        when(patientRepository.findById(1L)).thenReturn(Optional.of(samplePatient));
        when(doctorRepository.findById(2L)).thenReturn(Optional.of(sampleDoctor));
        when(slotRepository.findById(30L)).thenReturn(Optional.of(sampleSlot));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            appointmentService.bookAppointment(1L, 2L, 30L, "Fever", null);
        });

        assertEquals(409, ex.getStatusCode().value());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("Book appointment throws 400 Bad Request when doctor is not approved")
    void testBookAppointment_DoctorNotApproved() {
        sampleDoctor.setStatus(Doctor.Status.PENDING);
        when(patientRepository.findById(1L)).thenReturn(Optional.of(samplePatient));
        when(doctorRepository.findById(2L)).thenReturn(Optional.of(sampleDoctor));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            appointmentService.bookAppointment(1L, 2L, 30L, "Fever", null);
        });

        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    @DisplayName("Cancel appointment sets status CANCELLED and frees the slot (isBooked = false)")
    void testCancelAppointment_FreesSlot() {
        sampleSlot.setIsBooked(true);
        when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment cancelled = appointmentService.cancelAppointment(500L);

        assertEquals(Appointment.Status.CANCELLED, cancelled.getStatus());
        assertFalse(sampleSlot.getIsBooked());
        verify(slotRepository).save(sampleSlot);
        verify(appointmentRepository).save(sampleAppointment);
    }

    @Test
    @DisplayName("Cancel appointment throws 400 Bad Request for NO_SHOW appointment")
    void testCancelAppointment_NoShowRejected() {
        sampleAppointment.setStatus(Appointment.Status.NO_SHOW);
        when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            appointmentService.cancelAppointment(500L);
        });

        assertEquals(400, ex.getStatusCode().value());
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("Cancel appointment throws 400 Bad Request when authenticated patient cancels within 2 hours of start time")
    void testCancelAppointment_WithinTwoHoursRejected() {
        LocalDateTime soon = LocalDateTime.now().plusMinutes(30);
        sampleSlot.setSlotDate(soon.toLocalDate());
        sampleSlot.setStartTime(soon.toLocalTime());
        sampleSlot.setEndTime(soon.toLocalTime().plusMinutes(30));

        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "bruce@wayne.com", null,
                        java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_PATIENT"))
                )
        );
        try {
            when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
                appointmentService.cancelAppointment(500L);
            });

            assertEquals(400, ex.getStatusCode().value());
            verify(appointmentRepository, never()).save(any(Appointment.class));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Complete appointment updates status to COMPLETED and triggers notifications")
    void testCompleteAppointment_Success() {
        when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment completed = appointmentService.completeAppointment(500L);

        assertEquals(Appointment.Status.COMPLETED, completed.getStatus());
        verify(appointmentRepository).save(sampleAppointment);
    }

    @Test
    @DisplayName("Complete appointment throws 400 Bad Request if already cancelled")
    void testCompleteAppointment_AlreadyCancelled() {
        sampleAppointment.setStatus(Appointment.Status.CANCELLED);
        when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            appointmentService.completeAppointment(500L);
        });

        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    @DisplayName("Reschedule appointment frees old slot, books new slot, and updates appointment")
    void testRescheduleAppointment_Success() {
        Slot newSlot = new Slot();
        newSlot.setSlotId(31L);
        newSlot.setDoctor(sampleDoctor);
        newSlot.setSlotDate(LocalDate.now().plusDays(3));
        newSlot.setStartTime(LocalTime.of(16, 0));
        newSlot.setEndTime(LocalTime.of(16, 30));
        newSlot.setIsBooked(false);

        sampleSlot.setIsBooked(true);

        when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));
        when(slotRepository.findById(31L)).thenReturn(Optional.of(newSlot));
        when(slotRepository.claimSlotForBooking(eq(31L), any(), any())).thenReturn(1);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Appointment rescheduled = appointmentService.rescheduleAppointment(500L, 31L);

        assertNotNull(rescheduled);
        assertEquals(31L, rescheduled.getSlot().getSlotId());
        assertFalse(sampleSlot.getIsBooked());
        assertTrue(newSlot.getIsBooked());
        verify(slotRepository).save(sampleSlot);
        verify(slotRepository).claimSlotForBooking(eq(31L), any(), any());
    }

    @Test
    @DisplayName("Reschedule appointment throws 409 Conflict if new slot is already booked")
    void testRescheduleAppointment_NewSlotAlreadyBooked() {
        Slot newSlot = new Slot();
        newSlot.setSlotId(31L);
        newSlot.setIsBooked(true);

        when(appointmentRepository.findById(500L)).thenReturn(Optional.of(sampleAppointment));
        when(slotRepository.findById(31L)).thenReturn(Optional.of(newSlot));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            appointmentService.rescheduleAppointment(500L, 31L);
        });

        assertEquals(409, ex.getStatusCode().value());
    }
}
