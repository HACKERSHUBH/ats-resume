package com.atsresume.service;

import com.atsresume.model.Dtos.AtsReport;
import com.atsresume.model.Dtos.TailorRequest;
import com.atsresume.model.Dtos.TailorResponse;
import com.atsresume.model.Resume;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Year;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
public class TailorService {
    private static final Pattern YEAR = Pattern.compile("(19|20)\\d{2}");

    private final AtsScoringService scoring;
    private final JobDescriptionAnalyzer jdAnalyzer;
    private final ResumeParserService parser;
    private final AiRewriter ai;
    private final ObjectMapper mapper;

    public TailorService(AtsScoringService scoring, JobDescriptionAnalyzer jdAnalyzer, ResumeParserService parser,
                         AiRewriter ai, ObjectMapper mapper) {
        this.scoring = scoring;
        this.jdAnalyzer = jdAnalyzer;
        this.parser = parser;
        this.ai = ai;
        this.mapper = mapper;
    }

    public TailorResponse tailor(TailorRequest req) {
        if (TextUtil.isBlank(req.jobDescription())) throw new ResponseStatusException(BAD_REQUEST, "Job description is required");
        Resume original = req.resume() != null ? req.resume() : parser.parse(req.resumeText());
        if (req.resume() == null && TextUtil.isBlank(req.resumeText())) throw new ResponseStatusException(BAD_REQUEST, "Resume is required");

        AtsReport before = req.resume() == null ? scoring.score(req.resumeText(), req.jobDescription())
                : scoring.score(original, req.jobDescription());
        Resume r = mapper.convertValue(original, Resume.class);
        JobDescriptionAnalyzer.Analysis a = jdAnalyzer.analyze(req.jobDescription());
        List<String> changes = new ArrayList<>();
        List<String> confirmed = Optional.ofNullable(req.confirmedSkills()).orElse(List.of());

        String target = !TextUtil.isBlank(req.targetTitle()) ? req.targetTitle().trim() : a.title();
        if (!TextUtil.isBlank(target) && !target.equalsIgnoreCase(r.getTitle())) {
            r.setTitle(target);
            changes.add("Set headline to the target job title \"" + target + "\".");
        }

        tailorSkills(r, a, confirmed, changes);

        Set<String> terms = new LinkedHashSet<>(a.skills().keySet());
        terms.addAll(a.keywords().keySet());
        int strengthened = 0, reordered = 0;
        for (Resume.Experience e : r.getExperience()) {
            List<String> bullets = new ArrayList<>();
            for (String b : e.getBullets()) {
                String s = strengthen(b);
                if (!s.equals(b)) strengthened++;
                bullets.add(s);
            }
            List<String> sorted = new ArrayList<>(bullets);
            sorted.sort(Comparator.comparingInt((String b) -> -relevance(b, terms)));
            if (!sorted.equals(bullets)) reordered++;
            e.setBullets(sorted);
        }
        if (strengthened > 0) changes.add("Replaced weak phrasing with strong action verbs in " + strengthened + " bullet(s).");
        if (reordered > 0) changes.add("Moved the most job-relevant bullets to the top in " + reordered + " role(s).");

        List<Resume.Project> projects = new ArrayList<>(r.getProjects());
        projects.sort(Comparator.comparingInt((Resume.Project p) ->
                -relevance(p.getName() + " " + p.getTechnologies() + " " + String.join(" ", p.getBullets()), terms)));
        if (!projects.equals(r.getProjects())) { r.setProjects(projects); changes.add("Reordered projects by relevance to the job."); }

        boolean aiUsed = ai.rewrite(r, req.jobDescription(), target, r.allSkills());
        if (aiUsed) {
            changes.add("AI rewrote the summary and experience bullets using job-description terminology (no new facts added).");
        } else {
            String summary = buildSummary(r, a, target);
            if (!summary.equals(r.getSummary())) {
                r.setSummary(summary);
                changes.add("Rewrote the professional summary around the target title and top matching skills.");
            }
        }

        List<String> weak = r.getExperience().stream().flatMap(e -> e.getBullets().stream())
                .filter(b -> !TextUtil.METRIC.matcher(b.toLowerCase()).find()).limit(3).toList();
        if (!weak.isEmpty()) changes.add("Tip: add numbers to bullets such as \"" + truncate(weak.get(0)) + "\" (%, $, time, scale).");

        AtsReport after = scoring.score(r, req.jobDescription());
        return new TailorResponse(r, before, after, changes, aiUsed);
    }

    private void tailorSkills(Resume r, JobDescriptionAnalyzer.Analysis a, List<String> confirmed, List<String> changes) {
        LinkedHashMap<String, String> skills = new LinkedHashMap<>();
        r.allSkills().forEach(s -> skills.putIfAbsent(TextUtil.normalize(s).trim(), s.trim()));
        List<String> added = new ArrayList<>();
        for (String c : confirmed) {
            String k = TextUtil.normalize(c).trim();
            if (!k.isEmpty() && !skills.containsKey(k)) { skills.put(k, TextUtil.capitalizeSkill(k)); added.add(TextUtil.capitalizeSkill(k)); }
        }
        List<String> jdOrder = new ArrayList<>(a.skills().keySet());
        Comparator<String> byJd = Comparator.comparingInt(s -> {
            String k = TextUtil.normalize(s).trim();
            int i = jdOrder.indexOf(k);
            if (i < 0) i = jdOrder.indexOf(jdOrder.stream().filter(j -> TextUtil.contains(k, j)).findFirst().orElse(""));
            return i < 0 ? Integer.MAX_VALUE : i;
        });
        if (!added.isEmpty()) changes.add("Added confirmed skills: " + String.join(", ", added) + ".");
        if (r.getSkillGroups().isEmpty()) {
            List<String> ordered = skills.values().stream().sorted(byJd).collect(Collectors.toList());
            if (!ordered.equals(r.getSkills())) changes.add("Reordered skills so those requested in the job description appear first.");
            r.setSkills(ordered);
            return;
        }
        if (!added.isEmpty()) {
            Resume.SkillGroup target = r.getSkillGroups().stream().filter(g -> g.getCategory().isBlank()).findFirst().orElseGet(() -> {
                Resume.SkillGroup g = new Resume.SkillGroup("Additional Skills", List.of());
                r.getSkillGroups().add(g);
                return g;
            });
            target.getItems().addAll(added);
        }
        boolean moved = false;
        for (Resume.SkillGroup g : r.getSkillGroups()) {
            List<String> sorted = g.getItems().stream().sorted(byJd).collect(Collectors.toList());
            moved |= !sorted.equals(g.getItems());
            g.setItems(sorted);
        }
        if (moved) changes.add("Reordered skills within each category so job-description matches appear first.");
        r.setSkills(r.allSkills());
    }

    private String buildSummary(Resume r, JobDescriptionAnalyzer.Analysis a, String target) {
        String resumeNorm = TextUtil.normalize(String.join(" ", r.allSkills()) + " " + ResumeTextRenderer.toText(r));
        List<String> top = a.skills().keySet().stream().filter(s -> TextUtil.contains(resumeNorm, s))
                .limit(5).map(TextUtil::capitalizeSkill).toList();
        int years = yearsOfExperience(r);
        String role = TextUtil.isBlank(target) ? (TextUtil.isBlank(r.getTitle()) ? "Professional" : r.getTitle()) : target;
        StringBuilder sb = new StringBuilder("Results-driven ").append(role);
        if (years > 0) sb.append(" with ").append(years).append("+ years of experience");
        if (!top.isEmpty()) sb.append(years > 0 ? " in " : " skilled in ").append(joinHuman(top));
        sb.append('.');
        String existing = Optional.ofNullable(r.getSummary()).orElse("").trim();
        if (!existing.isEmpty()) {
            List<String> sentences = Arrays.stream(existing.split("(?<=[.!?])\\s+"))
                    .filter(s -> !s.toLowerCase().contains("years of experience") && !s.toLowerCase().startsWith("results-driven"))
                    .toList();
            for (String s : sentences) {
                if (TextUtil.wordCount(sb.toString()) + TextUtil.wordCount(s) > 75) break;
                sb.append(' ').append(s.trim());
            }
        } else if (!r.getExperience().isEmpty()) {
            sb.append(" Proven track record of delivering high-quality solutions in cross-functional teams.");
        }
        return sb.toString().replaceAll("\\b(I|my|me)\\b ", "");
    }

    private int yearsOfExperience(Resume r) {
        int min = Integer.MAX_VALUE, max = 0, now = Year.now().getValue();
        for (Resume.Experience e : r.getExperience()) {
            Matcher s = YEAR.matcher(Optional.ofNullable(e.getStartDate()).orElse(""));
            if (s.find()) min = Math.min(min, Integer.parseInt(s.group()));
            String end = Optional.ofNullable(e.getEndDate()).orElse("");
            Matcher en = YEAR.matcher(end);
            if (en.find()) max = Math.max(max, Integer.parseInt(en.group()));
            else if (end.isBlank() || end.toLowerCase().matches(".*(present|current|now|date).*")) max = now;
        }
        return min == Integer.MAX_VALUE || max < min ? 0 : Math.max(max - min, 1);
    }

    static String strengthen(String bullet) {
        String b = bullet.trim();
        String lower = b.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> w : Lexicon.WEAK_PHRASES.entrySet()) {
            if (lower.startsWith(w.getKey() + " ")) {
                String rest = b.substring(w.getKey().length()).trim();
                String first = rest.split("\\s+")[0].toLowerCase(Locale.ROOT);
                if (first.length() > 5 && first.endsWith("ing")) {
                    return pastTense(first) + rest.substring(first.length());
                }
                return w.getValue() + " " + rest;
            }
        }
        return b.isEmpty() ? b : Character.toUpperCase(b.charAt(0)) + b.substring(1);
    }

    private static final Map<String, String> IRREGULAR = Map.of("leading", "Led", "building", "Built", "writing", "Wrote",
            "running", "Ran", "making", "Made", "driving", "Drove", "setting", "Set", "teaching", "Taught", "overseeing", "Oversaw");

    static String pastTense(String gerund) {
        String irr = IRREGULAR.get(gerund);
        if (irr != null) return irr;
        String stem = gerund.substring(0, gerund.length() - 3);
        String past = stem.endsWith("e") ? stem + "d" : stem + "ed";
        return Character.toUpperCase(past.charAt(0)) + past.substring(1);
    }

    private int relevance(String text, Set<String> terms) {
        String n = TextUtil.normalize(text);
        int score = 0;
        for (String t : terms) if (TextUtil.contains(n, t)) score += t.contains(" ") ? 3 : 2;
        if (TextUtil.METRIC.matcher(n).find()) score += 1;
        return score;
    }

    private static String joinHuman(List<String> items) {
        if (items.size() <= 1) return String.join("", items);
        return String.join(", ", items.subList(0, items.size() - 1)) + " and " + items.get(items.size() - 1);
    }

    private static String truncate(String s) {
        return s.length() > 70 ? s.substring(0, 67) + "..." : s;
    }
}
