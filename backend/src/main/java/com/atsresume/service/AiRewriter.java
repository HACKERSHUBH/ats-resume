package com.atsresume.service;

import com.atsresume.model.Resume;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.*;

@Component
public class AiRewriter {
    private static final Logger log = LoggerFactory.getLogger(AiRewriter.class);

    private final String apiKey;
    private final String model;
    private final RestClient client;
    private final ObjectMapper mapper;

    public AiRewriter(@Value("${app.ai.base-url}") String baseUrl, @Value("${app.ai.api-key:}") String apiKey,
                      @Value("${app.ai.model}") String model, ObjectMapper mapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.mapper = mapper;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(10_000);
        f.setReadTimeout(60_000);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(f).build();
    }

    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    public boolean rewrite(Resume resume, String jobDescription, String targetTitle, List<String> confirmedSkills) {
        if (!enabled()) return false;
        try {
            Map<String, Object> input = new LinkedHashMap<>();
            input.put("targetTitle", targetTitle);
            input.put("summary", resume.getSummary());
            input.put("skills", resume.allSkills());
            List<Map<String, Object>> exp = new ArrayList<>();
            for (Resume.Experience e : resume.getExperience()) {
                exp.add(Map.of("role", e.getRole(), "company", e.getCompany(), "bullets", e.getBullets()));
            }
            input.put("experience", exp);

            String system = """
                    You are an expert resume writer who optimizes resumes for Applicant Tracking Systems (Workday, Taleo, iCIMS, Greenhouse, Lever).
                    Rewrite the candidate's summary and experience bullets to align with the job description.
                    STRICT RULES:
                    - Never invent employers, titles, dates, degrees, tools, numbers or achievements that are not in the input.
                    - You may only use skills listed in the input "skills" array.
                    - Use exact job-description terminology where the candidate's existing content supports it.
                    - Start every bullet with a strong past-tense action verb (present tense only for a current role if already used).
                    - Keep each bullet under 30 words; keep the same number of bullets per role and the same order of roles.
                    - Summary: 3 sentences, max 70 words, include the target title, no first-person pronouns.
                    - Plain text only, no markdown, no emojis.
                    Respond ONLY with JSON: {"summary": string, "experience": [{"bullets": [string]}]}
                    """;
            String user = "JOB DESCRIPTION:\n" + jobDescription + "\n\nCANDIDATE RESUME (JSON):\n" + mapper.writeValueAsString(input);

            Map<String, Object> body = Map.of(
                    "model", model,
                    "temperature", 0.3,
                    "response_format", Map.of("type", "json_object"),
                    "messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));

            JsonNode res = client.post().uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(JsonNode.class);
            String content = res.path("choices").path(0).path("message").path("content").asText("");
            content = content.replaceAll("(?s)^```(json)?|```$", "").trim();
            JsonNode out = mapper.readTree(content);

            if (out.hasNonNull("summary") && !out.get("summary").asText().isBlank()) resume.setSummary(out.get("summary").asText().trim());
            JsonNode exps = out.path("experience");
            for (int i = 0; i < Math.min(exps.size(), resume.getExperience().size()); i++) {
                List<String> bullets = new ArrayList<>();
                exps.get(i).path("bullets").forEach(b -> { if (!b.asText().isBlank()) bullets.add(b.asText().trim()); });
                if (bullets.size() == resume.getExperience().get(i).getBullets().size()) resume.getExperience().get(i).setBullets(bullets);
            }
            return true;
        } catch (Exception e) {
            log.warn("AI rewrite failed, falling back to rule-based tailoring: {}", e.getMessage());
            return false;
        }
    }
}
