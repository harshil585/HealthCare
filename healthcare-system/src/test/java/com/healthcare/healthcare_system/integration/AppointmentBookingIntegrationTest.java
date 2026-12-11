package com.healthcare.healthcare_system.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class AppointmentBookingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private String adminToken;

    @BeforeEach
    void setupAdmin() {
        userRepository.findByEmail("admin.e2e@test.com").orElseGet(() -> {
            User a = new User();
            a.setName("E2E Admin");
            a.setEmail("admin.e2e@test.com");
            a.setPassword(passwordEncoder.encode("adminPass123"));
            a.setRole("ADMIN");
            a.setIsActive(true);
            return userRepository.save(a);
        });
        adminToken = jwtUtil.generateToken("admin.e2e@test.com", "ADMIN");
    }

    @Test
    @DisplayName("Full E2E: Admin creates doctor & multi-shift schedule -> Patient books -> 2nd patient gets 409 -> Cancel frees slot -> Re-book -> Complete & Review")
    void testFullAppointmentLifecycleAndPersistence() throws Exception {
        String suffix = String.valueOf(System.currentTimeMillis());

        // 1. Admin creates a doctor
        String docEmail = "dr.e2e." + suffix + "@test.com";
        MvcResult docRes = mockMvc.perform(post("/doctor")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{" +
                        "\"name\":\"Dr. E2E Cardio\"," +
                        "\"email\":\"" + docEmail + "\"," +
                        "\"password\":\"docPass123\"," +
                        "\"phone\":\"555-1111\"," +
                        "\"specializationName\":\"Cardiology\"," +
                        "\"hospitalName\":\"E2E General Hospital\"," +
                        "\"experienceYears\":12," +
                        "\"licenseNumber\":\"LIC-E2E-" + suffix + "\"," +
                        "\"consultationFee\":600," +
                        "\"autoApprove\":true" +
                        "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andReturn();

        JsonNode docJson = objectMapper.readTree(docRes.getResponse().getContentAsString());
        long doctorId = docJson.get("doctorId").asLong();

        // 2. Admin configures 2 non-overlapping shifts for tomorrow's day of week
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        String tomorrowDay = tomorrow.getDayOfWeek().name();

        mockMvc.perform(post("/slot/availability/doctor/" + doctorId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dayOfWeek\":\"" + tomorrowDay + "\",\"startTime\":\"09:00:00\",\"endTime\":\"11:00:00\",\"slotDurationMinutes\":30,\"isActive\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/slot/availability/doctor/" + doctorId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dayOfWeek\":\"" + tomorrowDay + "\",\"startTime\":\"14:00:00\",\"endTime\":\"16:00:00\",\"slotDurationMinutes\":30,\"isActive\":true}"))
                .andExpect(status().isOk());

        // Updating overlapping shift should not crash with IncorrectResultSizeDataAccessException
        mockMvc.perform(post("/slot/availability/doctor/" + doctorId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dayOfWeek\":\"" + tomorrowDay + "\",\"startTime\":\"09:00:00\",\"endTime\":\"12:00:00\",\"slotDurationMinutes\":30,\"isActive\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/slot/availability/doctor/" + doctorId + "/generate?daysLimit=3")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 3. Register and log in Patient 1 and Patient 2
        String pat1Email = "pat1.e2e." + suffix + "@test.com";
        String pat2Email = "pat2.e2e." + suffix + "@test.com";

        mockMvc.perform(post("/auth/patient/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Alice E2E\",\"email\":\"" + pat1Email + "\",\"password\":\"patPass123\",\"phone\":\"555-2222\",\"age\":\"29\",\"gender\":\"FEMALE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/patient/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bob E2E\",\"email\":\"" + pat2Email + "\",\"password\":\"patPass123\",\"phone\":\"555-3333\",\"age\":\"35\",\"gender\":\"MALE\"}"))
                .andExpect(status().isOk());

        MvcResult login1 = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + pat1Email + "\",\"password\":\"patPass123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode l1 = objectMapper.readTree(login1.getResponse().getContentAsString());
        String pat1Token = l1.get("token").asText();
        long pat1UserId = l1.get("user").get("userId").asLong();

        MvcResult login2 = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + pat2Email + "\",\"password\":\"patPass123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode l2 = objectMapper.readTree(login2.getResponse().getContentAsString());
        String pat2Token = l2.get("token").asText();
        long pat2UserId = l2.get("user").get("userId").asLong();

        long pat1Id = objectMapper.readTree(
                mockMvc.perform(get("/patient/user/" + pat1UserId).header("Authorization", "Bearer " + pat1Token))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()
        ).get("id").asLong();

        long pat2Id = objectMapper.readTree(
                mockMvc.perform(get("/patient/user/" + pat2UserId).header("Authorization", "Bearer " + pat2Token))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()
        ).get("id").asLong();

        // 4. Patient 1 queries available slots (both morning and afternoon shifts must exist!)
        MvcResult slotsRes = mockMvc.perform(get("/slot/available/" + doctorId + "/date?date=" + tomorrow)
                .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode slotsArr = objectMapper.readTree(slotsRes.getResponse().getContentAsString());
        assertEquals(10, slotsArr.size(), "6 morning slots (09:00-12:00) + 4 afternoon slots (14:00-16:00) = 10 slots");
        long slotId = slotsArr.get(0).get("slotId").asLong();

        // 5. Patient 1 reserves slot; Patient 2 cannot reserve or steal-book it (409 Conflict)
        mockMvc.perform(post("/slot/" + slotId + "/reserve")
                .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/slot/" + slotId + "/reserve")
                .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/appointment/book?patientId=" + pat2Id + "&doctorId=" + doctorId + "&slotId=" + slotId)
                .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isConflict());

        // 6. Patient 1 books the reserved slot
        MvcResult bookRes = mockMvc.perform(post("/appointment/book?patientId=" + pat1Id + "&doctorId=" + doctorId + "&slotId=" + slotId + "&symptoms=Chest%20tightness")
                .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andReturn();
        long appt1Id = objectMapper.readTree(bookRes.getResponse().getContentAsString()).get("appointmentId").asLong();

        // 7. Patient 1 cancels appointment -> slot is freed and Patient 2 can now book it!
        mockMvc.perform(delete("/appointment/" + appt1Id)
                .header("Authorization", "Bearer " + pat1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        MvcResult bookRes2 = mockMvc.perform(post("/appointment/book?patientId=" + pat2Id + "&doctorId=" + doctorId + "&slotId=" + slotId + "&symptoms=Followup")
                .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andReturn();
        long appt2Id = objectMapper.readTree(bookRes2.getResponse().getContentAsString()).get("appointmentId").asLong();

        // 8. Doctor logs in, views appointment, completes it, writes summary
        String docToken = jwtUtil.generateToken(docEmail, "DOCTOR");
        mockMvc.perform(get("/appointment/doctor/" + doctorId)
                .header("Authorization", "Bearer " + docToken))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Bob E2E")));

        mockMvc.perform(put("/appointment/" + appt2Id + "/complete")
                .header("Authorization", "Bearer " + docToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(put("/appointment/" + appt2Id + "/summary")
                .header("Authorization", "Bearer " + docToken)
                .contentType(MediaType.TEXT_PLAIN)
                .content("Prescribed ECG and rest."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value("Prescribed ECG and rest."));

        // 9. Patient 2 submits review -> doctor rating updates
        mockMvc.perform(post("/review/add?patientId=" + pat2Id + "&doctorId=" + doctorId + "&rating=5&reviewText=Very%20thorough")
                .header("Authorization", "Bearer " + pat2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(5));

        mockMvc.perform(get("/doctor/" + doctorId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.reviewCount").value(1));

        // 10. Admin deactivates doctor -> hidden from public list
        mockMvc.perform(put("/doctor/" + doctorId + "/deactivate")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(false));

        mockMvc.perform(get("/doctor"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Dr. E2E Cardio"))));
    }
}
