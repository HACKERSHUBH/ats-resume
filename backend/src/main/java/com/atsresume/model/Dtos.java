package com.atsresume.model;

import java.util.List;
import java.util.Map;

public final class Dtos {
    private Dtos() {}

    public record ScoreRequest(String resumeText, Resume resume, String jobDescription) {}

    public record TailorRequest(String resumeText, Resume resume, String jobDescription,
                                List<String> confirmedSkills, String targetTitle) {}

    public record Suggestion(String severity, String category, String message) {}

    public record AtsReport(int overallScore, String verdict, Map<String, Integer> breakdown,
                            List<String> matchedSkills, List<String> missingSkills,
                            List<String> matchedKeywords, List<String> missingKeywords,
                            String detectedJobTitle, int wordCount, List<Suggestion> suggestions) {}

    public record TailorResponse(Resume resume, AtsReport before, AtsReport after,
                                 List<String> changes, boolean aiUsed) {}

    public record ParseResponse(String text, Resume resume) {}
}
