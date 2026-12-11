package com.healthcare.healthcare_system.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AIService {

    private static final Logger logger = LoggerFactory.getLogger(AIService.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Value("${gemini.api.key:}")
    private String apiKey;

    private RestTemplate restTemplate;

    @PostConstruct
    public void init() {
        if (!isApiKeyConfigured()) {
            logger.warn("⚠️ [GEMINI AI] Gemini API key (GEMINI_API_KEY) is not configured. Running AI assistant in simulated heuristic fallback mode.");
        } else {
            logger.info("✅ [GEMINI AI] Gemini API key configured. Live AI integration enabled.");
        }
    }

    private boolean isApiKeyConfigured() {
        return apiKey != null && !apiKey.trim().isEmpty()
                && !"mock_key".equalsIgnoreCase(apiKey.trim())
                && !"mock_api_key".equalsIgnoreCase(apiKey.trim())
                && !"your_gemini_api_key_here".equalsIgnoreCase(apiKey.trim());
    }

    private RestTemplate getRestTemplate() {
        if (restTemplate == null) {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(5000);
            factory.setReadTimeout(10000);
            restTemplate = new RestTemplate(factory);
        }
        return restTemplate;
    }

    /**
     * Analyzes patient symptoms to recommend a specialization, urgency level, and tailored advice.
     */
    public Map<String, Object> analyzeSymptoms(String symptoms) {
        if (symptoms == null || symptoms.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Symptoms description must not be empty");
        }
        String trimmedSymptoms = symptoms.trim();

        if (isApiKeyConfigured()) {
            try {
                RestTemplate rest = getRestTemplate();
                String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + apiKey;

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);

                String prompt = "You are a warm, empathetic, and comforting clinical assistant. Analyze these symptoms: \"" + trimmedSymptoms + "\". " +
                        "When giving advice, show genuine care, reassure the patient kindly, and offer practical, comforting next steps so they feel supported. " +
                        "Respond with a JSON object containing these exact keys: " +
                        "\"recommendedSpecialization\" (choose one of: Cardiologist, Dermatologist, Orthopedic Surgeon, Gastroenterologist, Ophthalmologist, Neurologist, General Physician), " +
                        "\"advice\" (a warm, comforting, and empathetic suggestion for the patient), " +
                        "\"urgencyLevel\" (choose one of: LOW, MEDIUM, HIGH, NORMAL).";

                Map<String, Object> bodyMap = Map.of(
                        "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                        "generationConfig", Map.of("responseMimeType", "application/json")
                );
                String requestBody = OBJECT_MAPPER.writeValueAsString(bodyMap);

                HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
                ResponseEntity<String> responseEntity = rest.postForEntity(url, entity, String.class);

                if (responseEntity.getStatusCode().is2xxSuccessful() && responseEntity.getBody() != null) {
                    JsonNode root = OBJECT_MAPPER.readTree(responseEntity.getBody());
                    JsonNode candidates = root.path("candidates");
                    if (candidates.isArray() && !candidates.isEmpty()) {
                        JsonNode parts = candidates.get(0).path("content").path("parts");
                        if (parts.isArray() && !parts.isEmpty()) {
                            JsonNode textNode = parts.get(0).path("text");
                            if (textNode.isTextual()) {
                                JsonNode innerJson = OBJECT_MAPPER.readTree(textNode.asText());
                                Map<String, Object> response = new HashMap<>();
                                response.put("symptomsAnalyzed", trimmedSymptoms);
                                response.put("recommendedSpecialization", innerJson.path("recommendedSpecialization").asText("General Physician"));
                                response.put("advice", innerJson.path("advice").asText("Please rest and consult a doctor."));
                                response.put("urgencyLevel", innerJson.path("urgencyLevel").asText("NORMAL"));
                                response.put("timestamp", System.currentTimeMillis());
                                response.put("aiProvider", "Gemini 1.5 Flash (Live API)");
                                return response;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("⚠️ [GEMINI AI] Gemini API call failed: {}. Falling back to heuristic engine.", e.getMessage());
            }
        }

        Map<String, Object> response = new HashMap<>();
        String lower = trimmedSymptoms.toLowerCase();

        String specialization = "General Physician";
        String advice = "Please take it easy, rest well, and stay hydrated. I recommend checking in with a general physician soon so they can examine you and ensure you're okay.";
        String urgency = "NORMAL";

        if (lower.contains("chest") || lower.contains("heart") || lower.contains("breath")) {
            specialization = "Cardiologist";
            advice = "I hear you, and this sounds concerning. Chest pain or difficulty breathing should be evaluated immediately. Please seek urgent medical care or visit the nearest emergency room right away.";
            urgency = "HIGH";
        } else if (lower.contains("skin") || lower.contains("rash") || lower.contains("itch")) {
            specialization = "Dermatologist";
            advice = "I understand skin irritation can be very uncomfortable. Try your best not to scratch the area, and keep it clean and gently moisturized until you can consult a dermatologist.";
            urgency = "LOW";
        } else if (lower.contains("bone") || lower.contains("joint") || lower.contains("fracture") || lower.contains("pain in leg")) {
            specialization = "Orthopedic Surgeon";
            advice = "I'm sorry to hear that. Please rest the affected limb and avoid putting any weight or pressure on it. You can gently apply an ice pack wrapped in a soft cloth to soothe the area and reduce any swelling.";
            urgency = "MEDIUM";
        } else if (lower.contains("stomach") || lower.contains("digestion") || lower.contains("acid") || lower.contains("vomit")) {
            specialization = "Gastroenterologist";
            advice = "I'm sorry you're feeling unwell. Try to rest, stick to a bland diet, and sip on warm water or clear fluids. It's best to avoid oily or spicy foods until you can consult a doctor.";
            urgency = "MEDIUM";
        } else if (lower.contains("eye") || lower.contains("vision") || lower.contains("blur")) {
            specialization = "Ophthalmologist";
            advice = "Eye issues can be stressful. Please try to rest your eyes and avoid screen time or bright lights. Do not rub your eyes, and consider wearing dark glasses for comfort until you consult an ophthalmologist.";
            urgency = "MEDIUM";
        } else if (lower.contains("headache") || lower.contains("brain") || lower.contains("migraine") || lower.contains("dizzy")) {
            specialization = "Neurologist";
            advice = "I'm sorry you're dealing with this discomfort. Rest in a quiet, dark room, and try to avoid bright screens or loud noises. Keep track of how long the pain lasts to help your neurologist when you meet.";
            urgency = "MEDIUM";
        }

        response.put("symptomsAnalyzed", trimmedSymptoms);
        response.put("recommendedSpecialization", specialization);
        response.put("advice", advice);
        response.put("urgencyLevel", urgency);
        response.put("timestamp", System.currentTimeMillis());
        response.put("aiProvider", "Gemini Health Assistant (Heuristic Engine)");

        return response;
    }

    /**
     * Generates a personalized medical summary report for a given consultation session.
     */
    public String generateAppointmentSummary(String doctorName, String patientName, String specialization) {
        if (isApiKeyConfigured()) {
            try {
                RestTemplate rest = getRestTemplate();
                String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=" + apiKey;

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);

                String prompt = "Generate a short, professional one-sentence medical summary report for a consultation session where patient " + patientName + " consulted with Dr. " + doctorName + " (" + specialization + "). Keep it concise.";
                String requestBody = OBJECT_MAPPER.writeValueAsString(
                        Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))))
                );

                HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);
                ResponseEntity<String> responseEntity = rest.postForEntity(url, entity, String.class);

                if (responseEntity.getStatusCode().is2xxSuccessful() && responseEntity.getBody() != null) {
                    JsonNode root = OBJECT_MAPPER.readTree(responseEntity.getBody());
                    JsonNode candidates = root.path("candidates");
                    if (candidates.isArray() && !candidates.isEmpty()) {
                        JsonNode parts = candidates.get(0).path("content").path("parts");
                        if (parts.isArray() && !parts.isEmpty()) {
                            JsonNode textNode = parts.get(0).path("text");
                            if (textNode.isTextual()) {
                                return textNode.asText().trim();
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("⚠️ [GEMINI AI] Gemini summary call failed: {}. Falling back to default summary.", e.getMessage());
            }
        }
        return "Patient " + patientName + " consulted with " + doctorName + " (" + specialization + "). "
             + "Session concluded successfully. Standard follow-up and monitoring recommended.";
    }
}
