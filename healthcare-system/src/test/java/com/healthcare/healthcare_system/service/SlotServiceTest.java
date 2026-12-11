package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.DoctorAvailability;
import com.healthcare.healthcare_system.entity.DoctorBlockedDate;
import com.healthcare.healthcare_system.entity.Slot;
import com.healthcare.healthcare_system.repository.DoctorAvailabilityRepository;
import com.healthcare.healthcare_system.repository.DoctorBlockedDateRepository;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.SlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class SlotServiceTest {

    @Mock
    private SlotRepository slotRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DoctorAvailabilityRepository availabilityRepository;

    @Mock
    private DoctorBlockedDateRepository blockedDateRepository;

    @InjectMocks
    private SlotService slotService;

    private Doctor approvedDoctor;
    private Slot sampleSlot;

    @BeforeEach
    void setUp() {
        approvedDoctor = new Doctor();
        approvedDoctor.setDoctorId(1L);
        approvedDoctor.setStatus(Doctor.Status.APPROVED);

        sampleSlot = new Slot();
        sampleSlot.setSlotId(10L);
        sampleSlot.setDoctor(approvedDoctor);
        sampleSlot.setSlotDate(LocalDate.now().plusDays(1));
        sampleSlot.setStartTime(LocalTime.of(10, 0));
        sampleSlot.setEndTime(LocalTime.of(10, 30));
        sampleSlot.setIsBooked(false);
    }

    @Test
    @DisplayName("Reserve slot succeeds when unbooked and conditional update updates 1 row")
    void testReserveSlot_Success() {
        when(slotRepository.findById(10L)).thenReturn(Optional.of(sampleSlot));
        when(slotRepository.reserveSlotAtomically(eq(10L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(1);

        Slot reserved = slotService.reserveSlot(10L);

        assertNotNull(reserved);
        assertNotNull(reserved.getReservedUntil());
        verify(slotRepository).reserveSlotAtomically(eq(10L), any(LocalDateTime.class), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("Reserve slot throws 409 Conflict when slot is already booked")
    void testReserveSlot_AlreadyBooked() {
        sampleSlot.setIsBooked(true);
        when(slotRepository.findById(10L)).thenReturn(Optional.of(sampleSlot));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            slotService.reserveSlot(10L);
        });

        assertEquals(409, ex.getStatusCode().value());
        verify(slotRepository, never()).reserveSlotAtomically(anyLong(), any(), any());
    }

    @Test
    @DisplayName("Reserve slot throws 409 Conflict when atomic conditional update fails (0 rows updated)")
    void testReserveSlot_ConcurrentConflict() {
        when(slotRepository.findById(10L)).thenReturn(Optional.of(sampleSlot));
        when(slotRepository.reserveSlotAtomically(eq(10L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(0);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            slotService.reserveSlot(10L);
        });

        assertEquals(409, ex.getStatusCode().value());
    }

    @Test
    @DisplayName("Expired lock allows re-reservation through conditional update")
    void testReserveSlot_ExpiredLockCanBeReserved() {
        // Expired reservation
        sampleSlot.setReservedUntil(LocalDateTime.now().minusMinutes(5));
        when(slotRepository.findById(10L)).thenReturn(Optional.of(sampleSlot));
        when(slotRepository.reserveSlotAtomically(eq(10L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(1);

        Slot reserved = slotService.reserveSlot(10L);

        assertNotNull(reserved);
        assertTrue(reserved.getReservedUntil().isAfter(LocalDateTime.now()));
    }

    @Test
    @DisplayName("Release slot clears reservation atomically")
    void testReleaseSlot_Success() {
        sampleSlot.setReservedUntil(LocalDateTime.now().plusMinutes(2));
        when(slotRepository.findById(10L)).thenReturn(Optional.of(sampleSlot));

        Slot released = slotService.releaseSlot(10L);

        assertNotNull(released);
        assertNull(released.getReservedUntil());
        verify(slotRepository).releaseSlotAtomically(10L);
    }

    @Test
    @DisplayName("Create bulk slots generates 16 slots of 30 minutes each")
    void testCreateBulkSlots() {
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(approvedDoctor));
        when(slotRepository.save(any(Slot.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<Slot> slots = slotService.createBulkSlots(1L, LocalDate.now().plusDays(2), LocalTime.of(9, 0));

        assertEquals(16, slots.size());
        assertEquals(LocalTime.of(9, 0), slots.get(0).getStartTime());
        assertEquals(LocalTime.of(9, 30), slots.get(0).getEndTime());
        assertEquals(LocalTime.of(16, 30), slots.get(15).getStartTime());
        assertEquals(LocalTime.of(17, 0), slots.get(15).getEndTime());
    }

    @Test
    @DisplayName("Seed slots for next days generates slots based on active templates")
    void testSeedSlotsForNextDays() {
        DoctorAvailability template = new DoctorAvailability();
        template.setDoctor(approvedDoctor);
        template.setDayOfWeek(LocalDate.now().plusDays(1).getDayOfWeek().name());
        template.setStartTime(LocalTime.of(9, 0));
        template.setEndTime(LocalTime.of(11, 0));
        template.setSlotDurationMinutes(60);
        template.setIsActive(true);

        when(availabilityRepository.findByDoctor_DoctorIdAndIsActiveTrue(1L)).thenReturn(List.of(template));
        when(doctorRepository.findById(1L)).thenReturn(Optional.of(approvedDoctor));
        when(slotRepository.findByDoctor_DoctorIdAndSlotDate(eq(1L), any(LocalDate.class))).thenReturn(List.of());

        slotService.seedSlotsForNextDays(1L, 2);

        verify(slotRepository, atLeastOnce()).save(any(Slot.class));
    }

    @Test
    @DisplayName("Generate slots skips break window and blocked dates")
    void testGenerateSlots_SkipsBreaksAndBlockedDates() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDate blockedDay = LocalDate.now().plusDays(2);

        DoctorAvailability template = new DoctorAvailability();
        template.setDoctor(approvedDoctor);
        template.setDayOfWeek(tomorrow.getDayOfWeek().name());
        template.setStartTime(LocalTime.of(9, 0));
        template.setEndTime(LocalTime.of(12, 0));
        template.setBreakStartTime(LocalTime.of(10, 0));
        template.setBreakEndTime(LocalTime.of(11, 0));
        template.setSlotDurationMinutes(60);
        template.setIsActive(true);

        when(slotRepository.findByDoctor_DoctorIdAndSlotDate(eq(1L), eq(tomorrow))).thenReturn(List.of());
        when(blockedDateRepository.existsByDoctor_DoctorIdAndBlockedDate(1L, tomorrow)).thenReturn(false);
        when(blockedDateRepository.existsByDoctor_DoctorIdAndBlockedDate(1L, blockedDay)).thenReturn(true);

        slotService.generateSlotsForDate(approvedDoctor, tomorrow, template);
        slotService.generateSlotsForDate(approvedDoctor, blockedDay, template);

        // 09:00-10:00 and 11:00-12:00 created (2 slots); 10:00-11:00 break skipped; blockedDay skipped completely
        verify(slotRepository, times(2)).save(any(Slot.class));
    }
}
