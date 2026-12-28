package com.atsresume.service;

import com.atsresume.model.Resume;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ProofreadService {
    private static final Logger log = LoggerFactory.getLogger(ProofreadService.class);

    public record Correction(String path, int offset, int length, String original, String replacement,
                             String message, String type) {}

    private record Field(String path, String text) {}

    private static final Set<String> LT_CATEGORIES = Set.of("TYPOS", "GRAMMAR", "CONFUSED_WORDS", "PUNCTUATION", "COMPOUNDING");

    private static final Map<String, String> MISSPELLINGS = Map.ofEntries(
            Map.entry("acheived", "achieved"), Map.entry("acheive", "achieve"), Map.entry("managment", "management"),
            Map.entry("developement", "development"), Map.entry("enviroment", "environment"), Map.entry("recieved", "received"),
            Map.entry("seperate", "separate"), Map.entry("succesful", "successful"), Map.entry("successfull", "successful"),
            Map.entry("experiance", "experience"), Map.entry("responsibilites", "responsibilities"), Map.entry("teh", "the"),
            Map.entry("implimented", "implemented"), Map.entry("implemeted", "implemented"), Map.entry("maintainance", "maintenance"),
            Map.entry("perfomance", "performance"), Map.entry("performace", "performance"), Map.entry("occured", "occurred"),
            Map.entry("comunication", "communication"), Map.entry("collaborated", "collaborated"), Map.entry("colaborated", "collaborated"),
            Map.entry("knowlege", "knowledge"), Map.entry("analysed", "analyzed"), Map.entry("optimised", "optimized"),
            Map.entry("begining", "beginning"), Map.entry("buisness", "business"), Map.entry("calender", "calendar"),
            Map.entry("independant", "independent"), Map.entry("leveraged", "leveraged"), Map.entry("liason", "liaison"),
            Map.entry("milestones", "milestones"), Map.entry("occassion", "occasion"), Map.entry("priviledge", "privilege"),
            Map.entry("proffesional", "professional"), Map.entry("profesional", "professional"), Map.entry("reponsible", "responsible"),
            Map.entry("responsable", "responsible"), Map.entry("strategical", "strategic"), Map.entry("techinal", "technical"),
            Map.entry("tecnical", "technical"), Map.entry("untill", "until"), Map.entry("wich", "which"), Map.entry("accross", "across"),
            Map.entry("archtecture", "architecture"), Map.entry("architecure", "architecture"), Map.entry("databse", "database"),
            Map.entry("deployement", "deployment"), Map.entry("intergration", "integration"), Map.entry("infrastucture", "infrastructure"));

    private static final Pattern WORD = Pattern.compile("[A-Za-z]+");
    private static final Pattern REPEAT = Pattern.compile("(?i)\\b([a-z]+)\\s+\\1\\b");
    private static final Pattern SPACE_BEFORE_PUNCT = Pattern.compile(" +([,.;:!?])");
    private static final Pattern NO_SPACE_AFTER_COMMA = Pattern.compile("(?<=[A-Za-z]),(?=[A-Za-z])");
    private static final Pattern MULTI_SPACE = Pattern.compile(" {2,}");
    private static final Pattern LONE_I = Pattern.compile("(?<![A-Za-z'])i(?![A-Za-z'])");

    private final RestClient client;
    private final boolean enabled;

    public ProofreadService(@Value("${app.proofread.url}") String url, @Value("${app.proofread.enabled:true}") boolean enabled) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(5_000);
        f.setReadTimeout(15_000);
        this.client = RestClient.builder().baseUrl(url).requestFactory(f).build();
        this.enabled = enabled;
    }

    public List<Correction> check(Resume r) {
        List<Field> fields = fields(r);
        Set<String> protectedTerms = new HashSet<>();
        r.allSkills().forEach(s -> Arrays.stream(s.toLowerCase().split("[\\s,/]+")).forEach(protectedTerms::add));
        Lexicon.SKILLS.forEach(s -> Arrays.stream(s.split(" ")).forEach(protectedTerms::add));

        List<Correction> out = new ArrayList<>(enabled ? languageTool(fields, protectedTerms) : List.of());
        for (Field f : fields) {
            for (Correction c : local(f)) {
                boolean overlaps = out.stream().anyMatch(o -> o.path().equals(c.path())
                        && c.offset() < o.offset() + o.length() && o.offset() < c.offset() + c.length());
                if (!overlaps) out.add(c);
            }
        }
        out.sort(Comparator.comparing(Correction::path).thenComparingInt(Correction::offset));
        return out;
    }

    private List<Field> fields(Resume r) {
        List<Field> f = new ArrayList<>();
        add(f, "title", r.getTitle());
        add(f, "summary", r.getSummary());
        for (int i = 0; i < r.getExperience().size(); i++) {
            List<String> b = r.getExperience().get(i).getBullets();
            for (int j = 0; j < b.size(); j++) add(f, "experience." + i + ".bullets." + j, b.get(j));
        }
        for (int i = 0; i < r.getProjects().size(); i++) add(f, "projects." + i + ".description", r.getProjects().get(i).getDescription());
        for (int i = 0; i < r.getAwards().size(); i++) add(f, "awards." + i + ".description", r.getAwards().get(i).getDescription());
        for (int i = 0; i < r.getCustomSections().size(); i++) {
            List<Resume.Award> items = r.getCustomSections().get(i).getItems();
            for (int j = 0; j < items.size(); j++) add(f, "customSections." + i + ".items." + j + ".description", items.get(j).getDescription());
        }
        for (int i = 0; i < r.getCertifications().size(); i++) add(f, "certifications." + i, r.getCertifications().get(i));
        return f;
    }

    private void add(List<Field> f, String path, String text) {
        if (!TextUtil.isBlank(text)) f.add(new Field(path, text));
    }

    private List<Correction> languageTool(List<Field> fields, Set<String> protectedTerms) {
        if (fields.isEmpty()) return List.of();
        StringBuilder sb = new StringBuilder();
        int[] starts = new int[fields.size()];
        for (int i = 0; i < fields.size(); i++) {
            starts[i] = sb.length();
            sb.append(fields.get(i).text()).append("\n\n");
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("text", sb.toString());
            form.add("language", "en-US");
            JsonNode res = client.post().uri("/check").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(JsonNode.class);
            if (res == null) throw new IllegalStateException("empty response");
            List<Correction> out = new ArrayList<>();
            for (JsonNode m : res.path("matches")) {
                String cat = m.path("rule").path("category").path("id").asText("");
                if (!LT_CATEGORIES.contains(cat) || m.path("replacements").isEmpty()) continue;
                int off = m.path("offset").asInt(), len = m.path("length").asInt();
                int idx = -1;
                for (int i = fields.size() - 1; i >= 0; i--) if (starts[i] <= off) { idx = i; break; }
                if (idx < 0) continue;
                Field f = fields.get(idx);
                int local = off - starts[idx];
                if (local + len > f.text().length()) continue;
                String original = f.text().substring(local, local + len);
                if ("TYPOS".equals(cat) && isProtected(original, protectedTerms)) continue;
                String rep = m.path("replacements").get(0).path("value").asText();
                if (rep.equals(original)) continue;
                out.add(new Correction(f.path(), local, len, original, rep, m.path("message").asText(),
                        "TYPOS".equals(cat) ? "spelling" : "grammar"));
            }
            return out;
        } catch (Exception e) {
            log.warn("LanguageTool unavailable, using offline rules only: {}", e.getMessage());
            return List.of();
        }
    }

    private boolean isProtected(String word, Set<String> protectedTerms) {
        String w = word.trim();
        return protectedTerms.contains(w.toLowerCase()) || w.matches(".*[\\d.#+/_@].*") || w.matches("[A-Z0-9]{2,}")
                || w.matches(".+[A-Z].*") || w.length() <= 2;
    }

    private List<Correction> local(Field f) {
        String t = f.text();
        List<Correction> out = new ArrayList<>();
        Matcher m = WORD.matcher(t);
        while (m.find()) {
            String fix = MISSPELLINGS.get(m.group().toLowerCase());
            if (fix != null && !fix.equalsIgnoreCase(m.group())) {
                out.add(new Correction(f.path(), m.start(), m.group().length(), m.group(), matchCase(m.group(), fix),
                        "Possible spelling mistake", "spelling"));
            }
        }
        m = REPEAT.matcher(t);
        while (m.find()) out.add(new Correction(f.path(), m.start(), m.group().length(), m.group(), m.group(1), "Repeated word", "grammar"));
        m = LONE_I.matcher(t);
        while (m.find()) out.add(new Correction(f.path(), m.start(), 1, "i", "I", "The pronoun \"I\" is capitalized", "grammar"));
        m = SPACE_BEFORE_PUNCT.matcher(t);
        while (m.find()) out.add(new Correction(f.path(), m.start(), m.group().length(), m.group(), m.group(1), "Remove space before punctuation", "grammar"));
        m = NO_SPACE_AFTER_COMMA.matcher(t);
        while (m.find()) out.add(new Correction(f.path(), m.start(), 1, ",", ", ", "Add a space after the comma", "grammar"));
        m = MULTI_SPACE.matcher(t);
        while (m.find()) out.add(new Correction(f.path(), m.start(), m.group().length(), m.group(), " ", "Extra whitespace", "grammar"));
        if (!f.path().startsWith("certifications") && Character.isLowerCase(t.charAt(0))) {
            Matcher w = WORD.matcher(t);
            if (w.find() && w.start() == 0) out.add(new Correction(f.path(), 0, w.group().length(), w.group(),
                    Character.toUpperCase(w.group().charAt(0)) + w.group().substring(1), "Start with a capital letter", "grammar"));
        }
        List<Correction> dedup = new ArrayList<>();
        out.stream().sorted(Comparator.comparingInt(Correction::offset)).forEach(c -> {
            if (dedup.isEmpty() || c.offset() >= dedup.get(dedup.size() - 1).offset() + dedup.get(dedup.size() - 1).length()) dedup.add(c);
        });
        return dedup;
    }

    private static String matchCase(String original, String fix) {
        if (original.equals(original.toUpperCase())) return fix.toUpperCase();
        if (Character.isUpperCase(original.charAt(0))) return Character.toUpperCase(fix.charAt(0)) + fix.substring(1);
        return fix;
    }
}
