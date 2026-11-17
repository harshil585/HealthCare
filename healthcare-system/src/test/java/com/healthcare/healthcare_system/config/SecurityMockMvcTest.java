package com.healthcare.healthcare_system.config;

import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.repository.UserRepository;
import com.healthcare.healthcare_system.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class SecurityMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void initUsers() {
        if (userRepository.findByEmail("admin.sec@test.com").isEmpty()) {
            User a = new User();
            a.setEmail("admin.sec@test.com");
            a.setName("Sec Admin");
            a.setPassword("pass123");
            a.setRole("ADMIN");
            userRepository.save(a);
        }
        if (userRepository.findByEmail("pat.sec@test.com").isEmpty()) {
            User p = new User();
            p.setEmail("pat.sec@test.com");
            p.setName("Sec Patient");
            p.setPassword("pass123");
            p.setRole("PATIENT");
            userRepository.save(p);
        }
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

        mockMvc.perform(put("/doctor/1/approve")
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
}
