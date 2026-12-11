package com.healthcare.healthcare_system.config;

import com.healthcare.healthcare_system.entity.Doctor;
import com.healthcare.healthcare_system.entity.Patient;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.repository.DoctorRepository;
import com.healthcare.healthcare_system.repository.PatientRepository;
import com.healthcare.healthcare_system.repository.UserRepository;
import com.healthcare.healthcare_system.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class SecurityMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Patient pat1;
    private Patient pat2;
    private Doctor doc1;
    private Doctor doc2;

    @BeforeEach
    void initUsers() {
        User admin = userRepository.findByEmail("admin.sec@test.com").orElseGet(() -> {
            User a = new User();
            a.setEmail("admin.sec@test.com");
            a.setName("Sec Admin");
            a.setPassword(passwordEncoder.encode("pass123"));
            a.setRole("ADMIN");
            a.setIsActive(true);
            return userRepository.save(a);
        });

        User p1User = userRepository.findByEmail("pat.sec@test.com").orElseGet(() -> {
            User p = new User();
            p.setEmail("pat.sec@test.com");
            p.setName("Sec Patient 1");
            p.setPassword(passwordEncoder.encode("pass123"));
            p.setRole("PATIENT");
            p.setIsActive(true);
            return userRepository.save(p);
        });
        pat1 = patientRepository.findByUser_UserId(p1User.getUserId()).orElseGet(() -> {
            Patient p = new Patient();
            p.setName("Sec Patient 1");
            p.setUser(p1User);
            return patientRepository.save(p);
        });

        User p2User = userRepository.findByEmail("pat2.sec@test.com").orElseGet(() -> {
            User p = new User();
            p.setEmail("pat2.sec@test.com");
            p.setName("Sec Patient 2");
            p.setPassword(passwordEncoder.encode("pass123"));
            p.setRole("PATIENT");
            p.setIsActive(true);
            return userRepository.save(p);
        });
        pat2 = patientRepository.findByUser_UserId(p2User.getUserId()).orElseGet(() -> {
            Patient p = new Patient();
            p.setName("Sec Patient 2");
            p.setUser(p2User);
            return patientRepository.save(p);
        });

        User d1User = userRepository.findByEmail("doc1.sec@test.com").orElseGet(() -> {
            User d = new User();
            d.setEmail("doc1.sec@test.com");
            d.setName("Dr. Sec One");
            d.setPassword(passwordEncoder.encode("pass123"));
            d.setRole("DOCTOR");
            d.setIsActive(true);
            return userRepository.save(d);
        });
        doc1 = doctorRepository.findByUser_UserId(d1User.getUserId()).orElseGet(() -> {
            Doctor d = new Doctor();
            d.setUser(d1User);
            d.setStatus(Doctor.Status.APPROVED);
            d.setIsActive(true);
            return doctorRepository.save(d);
        });

        User d2User = userRepository.findByEmail("doc2.sec@test.com").orElseGet(() -> {
            User d = new User();
            d.setEmail("doc2.sec@test.com");
            d.setName("Dr. Sec Two");
            d.setPassword(passwordEncoder.encode("pass123"));
            d.setRole("DOCTOR");
            d.setIsActive(true);
            return userRepository.save(d);
        });
        doc2 = doctorRepository.findByUser_UserId(d2User.getUserId()).orElseGet(() -> {
            Doctor d = new Doctor();
            d.setUser(d2User);
            d.setStatus(Doctor.Status.PENDING);
            d.setIsActive(true);
            return doctorRepository.save(d);
        });
    }

    @Test
    @DisplayName("Public health endpoint is accessible without authentication")
    void testPublicEndpointAccessible() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Protected endpoint returns 403 when unauthenticated")
    void testProtectedEndpointUnauthenticated() throws Exception {
        mockMvc.perform(get("/debug/db"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("User with PATIENT role is forbidden (403) from ADMIN approval endpoint")
    void testPatientForbiddenFromAdminEndpoint() throws Exception {
        String patientToken = jwtUtil.generateToken("pat.sec@test.com", "PATIENT");

        mockMvc.perform(put("/doctor/" + doc1.getDoctorId() + "/approve")
                .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("User with ADMIN role can access admin debug endpoint")
    void testAdminCanAccessAdminEndpoint() throws Exception {
        String adminToken = jwtUtil.generateToken("admin.sec@test.com", "ADMIN");

        mockMvc.perform(get("/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Public GET /doctor never leaks password hashes and hides PENDING doctors")
    void testPublicDoctorsHidesPasswordsAndPendingDoctors() throws Exception {
        mockMvc.perform(get("/doctor"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("Dr. Sec Two"))))
                .andExpect(content().string(containsString("Dr. Sec One")));
    }

    @Test
    @DisplayName("POST /auth/register ignores ADMIN role and assigns PATIENT")
    void testRegisterCannotEscalateToAdmin() throws Exception {
        String email = "escalate." + System.currentTimeMillis() + "@test.com";
        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Test User\",\"email\":\"" + email + "\",\"password\":\"secret123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PATIENT"));
    }

    @Test
    @DisplayName("Invalid login DTO triggers 400 Bad Request with validationErrors")
    void testLoginValidationFailure() throws Exception {
        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }

    @Test
    @DisplayName("PATIENT cannot list all patients, create doctors, or view another patient's profile")
    void testPatientIdorAndRbacBlocked() throws Exception {
        String patientToken = jwtUtil.generateToken("pat.sec@test.com", "PATIENT");

        mockMvc.perform(get("/patient")
                .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/patient/" + pat2.getId())
                .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/patient/" + pat2.getId())
                .header("Authorization", "Bearer " + patientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hacked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/doctor")
                .header("Authorization", "Bearer " + patientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Fake Doc\",\"email\":\"f@x.com\",\"password\":\"pass123\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/appointment/doctor/" + doc1.getDoctorId())
                .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DOCTOR cannot modify another doctor's profile or view another doctor's appointments")
    void testDoctorCrossOwnershipBlocked() throws Exception {
        String doc1Token = jwtUtil.generateToken("doc1.sec@test.com", "DOCTOR");

        mockMvc.perform(put("/doctor/" + doc2.getDoctorId())
                .header("Authorization", "Bearer " + doc1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"biography\":\"Tampered\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/appointment/doctor/" + doc2.getDoctorId())
                .header("Authorization", "Bearer " + doc1Token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("User cannot read another user's notifications")
    void testNotificationIdorBlocked() throws Exception {
        String pat1Token = jwtUtil.generateToken("pat.sec@test.com", "PATIENT");

        mockMvc.perform(get("/notification/user/" + pat2.getUser().getUserId())
                .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isForbidden());
    }
}
