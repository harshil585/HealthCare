package com.healthcare.healthcare_system.service;

import com.healthcare.healthcare_system.dto.AuthResponse;
import com.healthcare.healthcare_system.dto.DoctorRegisterRequest;
import com.healthcare.healthcare_system.dto.LoginRequest;
import com.healthcare.healthcare_system.dto.PatientRegisterRequest;
import com.healthcare.healthcare_system.dto.UserDTO;
import com.healthcare.healthcare_system.entity.*;
import com.healthcare.healthcare_system.repository.*;
import com.healthcare.healthcare_system.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private SpecializationRepository specializationRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private AuthService authService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User();
        sampleUser.setUserId(1L);
        sampleUser.setName("John Doe");
        sampleUser.setEmail("john@example.com");
        sampleUser.setPassword("encodedPassword123");
        sampleUser.setRole("PATIENT");
    }

    @Test
    @DisplayName("Register user encodes password and returns UserDTO")
    void testRegister_Success() {
        User inputUser = new User();
        inputUser.setName("John Doe");
        inputUser.setEmail("john@example.com");
        inputUser.setPassword("rawPassword123");

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("rawPassword123")).thenReturn("encodedPassword123");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        UserDTO result = authService.register(inputUser);

        assertNotNull(result);
        assertEquals("john@example.com", result.getEmail());
        verify(passwordEncoder).encode("rawPassword123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Register user with duplicate email throws 409 Conflict")
    void testRegister_DuplicateEmail() {
        User inputUser = new User();
        inputUser.setEmail("john@example.com");

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(sampleUser));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            authService.register(inputUser);
        });

        assertEquals(409, ex.getStatusCode().value());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Login with valid credentials returns JWT token and user info")
    void testLogin_Success() {
        LoginRequest request = new LoginRequest("john@example.com", "correctPassword");

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("correctPassword", "encodedPassword123")).thenReturn(true);
        when(jwtUtil.generateToken("john@example.com", "PATIENT")).thenReturn("valid.jwt.token");

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("valid.jwt.token", response.getToken());
        assertEquals("john@example.com", response.getUser().getEmail());
    }

    @Test
    @DisplayName("Login with wrong password throws 401 Unauthorized")
    void testLogin_WrongPassword() {
        LoginRequest request = new LoginRequest("john@example.com", "wrongPassword");

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("wrongPassword", "encodedPassword123")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            authService.login(request);
        });

        assertEquals(401, ex.getStatusCode().value());
        verify(jwtUtil, never()).generateToken(anyString(), anyString());
    }

    @Test
    @DisplayName("Login with non-existent email throws 401 Unauthorized")
    void testLogin_UserNotFound() {
        LoginRequest request = new LoginRequest("nonexistent@example.com", "password");

        when(userRepository.findByEmail("nonexistent@example.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            authService.login(request);
        });

        assertEquals(401, ex.getStatusCode().value());
    }

    @Test
    @DisplayName("Register patient creates User and Patient profile")
    void testRegisterPatient_Success() {
        PatientRegisterRequest request = new PatientRegisterRequest();
        request.setName("Alice");
        request.setEmail("alice@test.com");
        request.setPassword("password123");
        request.setPhone("1234567890");
        request.setAge("28");
        request.setGender("FEMALE");

        when(userRepository.findByEmail("alice@test.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setUserId(2L);
            return u;
        });

        UserDTO result = authService.registerPatient(request);

        assertNotNull(result);
        assertEquals("alice@test.com", result.getEmail());
        verify(patientRepository).save(any(Patient.class));
    }

    @Test
    @DisplayName("Register patient with invalid negative age throws 400 Bad Request")
    void testRegisterPatient_InvalidAge() {
        PatientRegisterRequest request = new PatientRegisterRequest();
        request.setName("Alice");
        request.setEmail("alice.badage@test.com");
        request.setPassword("password123");
        request.setAge("-5");
        request.setGender("FEMALE");

        when(userRepository.findByEmail("alice.badage@test.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> {
            authService.registerPatient(request);
        });

        assertEquals(400, ex.getStatusCode().value());
        verify(userRepository, never()).save(any(User.class));
        verify(patientRepository, never()).save(any(Patient.class));
    }

    @Test
    @DisplayName("Register doctor creates User and Doctor profile with PENDING status")
    void testRegisterDoctor_Success() {
        DoctorRegisterRequest request = new DoctorRegisterRequest();
        request.setName("Dr. Bob");
        request.setEmail("bob@hospital.com");
        request.setPassword("docPass123");
        request.setPhone("9876543210");
        request.setSpecializationName("Neurology");
        request.setHospitalName("Metro Hospital");
        request.setExperienceYears(8);
        request.setLicenseNumber("LIC-12345");

        when(userRepository.findByEmail("bob@hospital.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("docPass123")).thenReturn("encodedDocPass");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setUserId(3L);
            return u;
        });
        when(specializationRepository.findByName("Neurology")).thenReturn(Optional.empty());
        when(specializationRepository.save(any(Specialization.class))).thenAnswer(i -> i.getArgument(0));
        when(hospitalRepository.findByName("Metro Hospital")).thenReturn(Optional.empty());
        when(hospitalRepository.save(any(Hospital.class))).thenAnswer(i -> i.getArgument(0));

        UserDTO result = authService.registerDoctor(request);

        assertNotNull(result);
        verify(doctorRepository).save(argThat(doc -> doc.getStatus() == Doctor.Status.PENDING));
    }
}
