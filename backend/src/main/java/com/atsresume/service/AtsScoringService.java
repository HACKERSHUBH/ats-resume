package com.atsresume.service;

import com.atsresume.model.Dtos.AtsReport;
import com.atsresume.model.Dtos.Suggestion;
import com.atsresume.model.Resume;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class AtsScoringService {

    private static final Map<String, Integer> WEIGHTS = new LinkedHashMap<>();
    static {
        WEIGHTS.put("Hard Skills", 35);
        WEIGHTS.put("Keywords", 15);
        WEIGHTS.put("Job Title", 5);
        WEIGHTS.put("Sections", 10);
        WEIGHTS.put("Contact Info", 5);
        WEIGHTS.put("Measurable Impact", 12);
        WEIGHTS.put("Action Verbs", 8);
        WEIGHTS.put("Length", 5);
        WEIGHTS.put("Readability", 5);
    }
    private static final Set<String> JD_ONLY = Set.of("Hard Skills", "Keywords", "Job Title");

    private final JobDescriptionAnalyzer jdAnalyzer;

    public AtsScoringService(JobDescriptionAnalyzer jdAnalyzer) {
        this.jdAnalyzer = jdAnalyzer;
    }

    public AtsReport score(Resume resume, String jd) {
        return score(ResumeTextRenderer.toText(resume), jd);
    }

    public AtsReport score(String resumeText, String jd) {
        String raw = resumeText == null ? "" : resumeText;
        String norm = TextUtil.normalize(raw);
        boolean hasJd = !TextUtil.isBlank(jd);
        List<Suggestion> sug = new ArrayList<>();
        Map<String, Integer> b = new LinkedHashMap<>();

        List<String> matchedSkills = new ArrayList<>(), missingSkills = new ArrayList<>();
        List<String> matchedKw = new ArrayList<>(), missingKw = new ArrayList<>();
        String title = "";

        if (hasJd) {
            JobDescriptionAnalyzer.Analysis a = jdAnalyzer.analyze(jd);
            title = a.title();
            int totalW = 0, gotW = 0;
            for (Map.Entry<String, Integer> e : a.skills().entrySet()) {
                int w = Math.min(e.getValue(), 4);
                totalW += w;
                if (TextUtil.contains(norm, e.getKey())) { gotW += w; matchedSkills.add(e.getKey()); }
                else missingSkills.add(e.getKey());
            }
            b.put("Hard Skills", totalW == 0 ? 100 : pct(gotW, totalW));
            int kt = 0, kg = 0;
            for (Map.Entry<String, Integer> e : a.keywords().entrySet()) {
                int w = Math.min(e.getValue(), 3);
                kt += w;
                if (TextUtil.contains(norm, e.getKey())) { kg += w; matchedKw.add(e.getKey()); }
                else missingKw.add(e.getKey());
            }
            b.put("Keywords", kt == 0 ? 100 : pct(kg, kt));
            b.put("Job Title", titleScore(norm, title));

            if (!missingSkills.isEmpty()) {
                sug.add(new Suggestion(b.get("Hard Skills") < 60 ? "high" : "medium", "Hard Skills",
                        "Add these skills from the job description if you genuinely have them: "
                                + missingSkills.stream().limit(10).map(TextUtil::capitalizeSkill).collect(Collectors.joining(", "))
                                + ". Mention them in both the Skills section and inside experience bullets."));
            }
            if (!missingKw.isEmpty() && b.get("Keywords") < 70) {
                sug.add(new Suggestion("medium", "Keywords", "Weave in recurring job-description terms: "
                        + String.join(", ", missingKw.stream().limit(8).toList()) + "."));
            }
            if (!title.isBlank() && b.get("Job Title") < 100) {
                sug.add(new Suggestion("medium", "Job Title", "Use the exact target job title \"" + title
                        + "\" in your headline or summary - recruiters often search by title."));
            }
        }

        Set<String> sections = detectSections(norm);
        boolean hasSummary = sections.stream().anyMatch(s -> s.contains("summary") || s.equals("profile") || s.contains("objective"));
        boolean hasExp = sections.stream().anyMatch(s -> s.contains("experience") || s.contains("history"));
        boolean hasEdu = sections.stream().anyMatch(s -> s.contains("education") || s.contains("academic"));
        boolean hasSkills = sections.stream().anyMatch(s -> s.contains("skills") || s.contains("competencies"));
        int secScore = (hasSummary ? 20 : 0) + (hasExp ? 35 : 0) + (hasEdu ? 20 : 0) + (hasSkills ? 25 : 0);
        b.put("Sections", secScore);
        if (!hasExp) sug.add(new Suggestion("high", "Sections", "Add a clearly titled \"Professional Experience\" section."));
        if (!hasSkills) sug.add(new Suggestion("high", "Sections", "Add a \"Skills\" section - ATS parsers look for it explicitly."));
        if (!hasEdu) sug.add(new Suggestion("medium", "Sections", "Add an \"Education\" section with degree, institution and dates."));
        if (!hasSummary) sug.add(new Suggestion("low", "Sections", "Add a 2-4 line \"Professional Summary\" targeted to the role."));

        boolean email = TextUtil.EMAIL.matcher(raw).find();
        boolean phone = TextUtil.PHONE.matcher(raw).find();
        boolean linkedin = TextUtil.LINKEDIN.matcher(raw).find();
        b.put("Contact Info", (email ? 45 : 0) + (phone ? 40 : 0) + (linkedin ? 15 : 0));
        if (!email || !phone) sug.add(new Suggestion("high", "Contact Info", "Include both an email and a phone number in plain text at the top."));
        if (!linkedin) sug.add(new Suggestion("low", "Contact Info", "Add your LinkedIn profile URL."));

        List<String> bullets = bulletLines(raw);
        long withMetric = bullets.stream().filter(l -> TextUtil.METRIC.matcher(l.toLowerCase()).find()).count();
        long withVerb = bullets.stream().filter(l -> Lexicon.ACTION_VERBS.contains(TextUtil.firstWord(l))).count();
        int n = Math.max(bullets.size(), 1);
        b.put("Measurable Impact", Math.min(100, (int) Math.round(withMetric * 100.0 / n / 0.5)));
        b.put("Action Verbs", Math.min(100, (int) Math.round(withVerb * 100.0 / n / 0.7)));
        if (bullets.isEmpty()) {
            sug.add(new Suggestion("high", "Readability", "Describe each role with 3-6 bullet points instead of paragraphs."));
        } else {
            if (b.get("Measurable Impact") < 70) sug.add(new Suggestion("high", "Measurable Impact",
                    "Only " + withMetric + " of " + bullets.size() + " bullets contain numbers. Quantify results (%, $, time saved, users, scale)."));
            if (b.get("Action Verbs") < 70) sug.add(new Suggestion("medium", "Action Verbs",
                    "Start bullets with strong action verbs (Led, Engineered, Optimized, Delivered) instead of \"Responsible for\" / \"Worked on\"."));
        }

        int words = TextUtil.wordCount(raw);
        int len = words >= 400 && words <= 900 ? 100 : words >= 250 && words <= 1200 ? 70 : words >= 150 ? 40 : 15;
        b.put("Length", len);
        if (words < 400) sug.add(new Suggestion("medium", "Length", "Resume is short (" + words + " words). Aim for 400-900 words."));
        if (words > 1200) sug.add(new Suggestion("medium", "Length", "Resume is long (" + words + " words). Trim to the most relevant 1-2 pages."));

        int read = 100;
        long pronouns = TextUtil.tokens(norm).stream().filter(t -> t.equals("i") || t.equals("me") || t.equals("my")).count();
        if (pronouns > 2) { read -= 30; sug.add(new Suggestion("low", "Readability", "Avoid first-person pronouns (I, me, my) in a resume.")); }
        long longBullets = bullets.stream().filter(l -> TextUtil.wordCount(l) > 35).count();
        if (longBullets > 0) { read -= 30; sug.add(new Suggestion("low", "Readability", longBullets + " bullet(s) exceed 35 words. Keep bullets to 1-2 lines.")); }
        if (raw.matches("(?s).*[\\u2500-\\u257F\\u25A0-\\u25FF&&[^\\u25AA\\u25CF\\u25E6]].*")) {
            read -= 20; sug.add(new Suggestion("medium", "Readability", "Remove tables, boxes and graphic characters - many ATS cannot parse them."));
        }
        b.put("Readability", Math.max(read, 0));

        int totalWeight = 0, sum = 0;
        for (Map.Entry<String, Integer> w : WEIGHTS.entrySet()) {
            if (!hasJd && JD_ONLY.contains(w.getKey())) continue;
            totalWeight += w.getValue();
            sum += w.getValue() * b.getOrDefault(w.getKey(), 0);
        }
        int overall = totalWeight == 0 ? 0 : Math.round((float) sum / totalWeight);
        if (!hasJd) sug.add(0, new Suggestion("info", "Job Description", "Paste a job description to get a keyword match score."));
        sug.sort(Comparator.comparingInt(s -> List.of("high", "medium", "low", "info").indexOf(s.severity())));

        return new AtsReport(overall, verdict(overall), b,
                display(matchedSkills), display(missingSkills), matchedKw, missingKw, title, words, sug);
    }

    private List<String> display(List<String> skills) {
        return skills.stream().map(TextUtil::capitalizeSkill).toList();
    }

    private int titleScore(String norm, String title) {
        if (title.isBlank()) return 100;
        String t = TextUtil.normalize(title).replaceAll("[^a-z0-9+#./ ]", " ").trim();
        if (TextUtil.contains(norm, t)) return 100;
        List<String> words = Arrays.stream(t.split("\\s+")).filter(w -> w.length() > 2 && !Lexicon.STOPWORDS.contains(w)).toList();
        if (words.isEmpty()) return 100;
        long hit = words.stream().filter(w -> TextUtil.contains(norm, w)).count();
        return pct((int) hit, words.size()) * 8 / 10;
    }

    public static Set<String> detectSections(String norm) {
        Set<String> found = new HashSet<>();
        for (String line : norm.split("\\n")) {
            String l = line.replaceAll("[^a-z &]", "").trim();
            if (l.isEmpty() || l.length() > 40) continue;
            for (String h : Lexicon.SECTION_HEADINGS) {
                if (l.equals(h) || l.startsWith(h + " ") || l.endsWith(" " + h) || l.equals(h.replace(" ", ""))) found.add(h);
            }
        }
        return found;
    }

    public static List<String> bulletLines(String raw) {
        List<String> out = new ArrayList<>();
        for (String line : raw.split("\\R")) {
            String t = line.trim();
            if (t.matches("^[•\\-*▪●◦·➢►✓>].*") && TextUtil.wordCount(t) >= 4) out.add(t.replaceFirst("^[•\\-*▪●◦·➢►✓>]+\\s*", ""));
        }
        if (out.isEmpty()) {
            for (String line : raw.split("\\R")) {
                String t = line.trim();
                if (TextUtil.wordCount(t) >= 8 && t.matches(".*[a-z].*")) out.add(t);
            }
        }
        return out;
    }

    private static int pct(int a, int b) {
        return b == 0 ? 0 : Math.round(a * 100f / b);
    }

    private static String verdict(int s) {
        if (s >= 80) return "Excellent - highly likely to pass ATS screening";
        if (s >= 65) return "Good - likely to pass, a few improvements recommended";
        if (s >= 50) return "Fair - may be filtered out, tailor your resume";
        return "Needs work - high risk of ATS rejection";
    }
}
