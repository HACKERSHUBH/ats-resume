package com.atsresume.service;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class JobDescriptionAnalyzer {

    public record Analysis(String normalized, LinkedHashMap<String, Integer> skills,
                           LinkedHashMap<String, Integer> keywords, String title) {}

    private static final Pattern TITLE_LABEL = Pattern.compile(
            "(?im)^\\s*(job title|title|position|role)\\s*[:\\-]\\s*(.{3,80})$");
    private static final Pattern TITLE_WORDS = Pattern.compile(
            "(?i)\\b(engineer|developer|manager|analyst|designer|architect|consultant|specialist|lead|scientist|"
                    + "administrator|director|intern|associate|programmer|tester|officer|coordinator|executive|head)\\b");
    private static final Pattern IMPORTANT_LINE = Pattern.compile("(?i)(must|required|requirement|mandatory|essential|minimum)");

    public Analysis analyze(String jd) {
        String norm = TextUtil.normalize(jd);
        Map<String, Integer> skillCounts = new HashMap<>();
        for (String skill : Lexicon.SKILLS) {
            int c = TextUtil.count(norm, skill);
            if (c > 0) skillCounts.put(skill, c);
        }
        for (String line : norm.split("\\n")) {
            if (IMPORTANT_LINE.matcher(line).find()) {
                skillCounts.replaceAll((k, v) -> TextUtil.contains(line, k) ? v + 2 : v);
            }
        }
        dropSubsumed(skillCounts);

        Map<String, Integer> freq = new HashMap<>();
        for (String line : norm.split("\\n")) {
            List<String> toks = TextUtil.tokens(line);
            String prev = null;
            for (String t : toks) {
                boolean ok = t.length() > 2 && !Lexicon.STOPWORDS.contains(t) && !t.matches(".*\\d.*");
                if (ok) freq.merge(t, 1, Integer::sum);
                if (ok && prev != null) freq.merge(prev + " " + t, 1, Integer::sum);
                prev = ok ? t : null;
            }
        }
        Set<String> skillWords = skillCounts.keySet().stream()
                .flatMap(s -> Arrays.stream(s.split(" "))).collect(Collectors.toSet());
        LinkedHashMap<String, Integer> keywords = freq.entrySet().stream()
                .filter(e -> !skillCounts.containsKey(e.getKey()) && !skillWords.contains(e.getKey()))
                .filter(e -> e.getKey().contains(" ") ? e.getValue() >= 2 : e.getValue() >= 2)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(e -> -e.getKey().length()))
                .limit(20)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
        if (keywords.size() < 8) {
            freq.entrySet().stream()
                    .filter(e -> !e.getKey().contains(" ") && !skillCounts.containsKey(e.getKey())
                            && !skillWords.contains(e.getKey()) && !keywords.containsKey(e.getKey()) && e.getKey().length() > 4)
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .limit(12 - keywords.size())
                    .forEach(e -> keywords.put(e.getKey(), e.getValue()));
        }
        removeOverlappingUnigrams(keywords);

        LinkedHashMap<String, Integer> skills = skillCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
        return new Analysis(norm, skills, keywords, detectTitle(jd));
    }

    private void dropSubsumed(Map<String, Integer> skills) {
        Set<String> keys = new HashSet<>(skills.keySet());
        for (String k : keys) {
            for (String other : keys) {
                if (!other.equals(k) && other.contains(" ") && TextUtil.boundary(k).matcher(other).find()
                        && skills.getOrDefault(k, 0) <= skills.getOrDefault(other, 0)) {
                    skills.remove(k);
                }
            }
        }
    }

    private void removeOverlappingUnigrams(LinkedHashMap<String, Integer> keywords) {
        Set<String> bigramWords = keywords.keySet().stream().filter(k -> k.contains(" "))
                .flatMap(k -> Arrays.stream(k.split(" "))).collect(Collectors.toSet());
        keywords.keySet().removeIf(k -> !k.contains(" ") && bigramWords.contains(k) && keywords.size() > 8);
    }

    public String detectTitle(String jd) {
        if (TextUtil.isBlank(jd)) return "";
        Matcher m = TITLE_LABEL.matcher(jd);
        if (m.find()) return m.group(2).trim();
        for (String line : jd.split("\\R")) {
            String l = line.trim();
            if (l.isEmpty()) continue;
            if (l.length() <= 80 && TITLE_WORDS.matcher(l).find()) return l.replaceAll("[:|].*$", "").trim();
            break;
        }
        Matcher w = Pattern.compile("(?i)(?:hiring|seeking|looking for)\\s+(?:an?|the)?\\s*([A-Za-z/ ]{3,50}?"
                + "(engineer|developer|manager|analyst|designer|architect|consultant|specialist|scientist|lead))").matcher(jd);
        return w.find() ? w.group(1).trim() : "";
    }
}
