package com.atsresume.service;

import com.atsresume.model.Resume;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
public class ResumeParserService {

    private static final Pattern DATE_RANGE = Pattern.compile(
            "(?i)((?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?\\s+\\d{4}|\\d{1,2}/\\d{4}|\\d{4})"
                    + "\\s*(?:-|–|—|to)\\s*"
                    + "((?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?\\s+\\d{4}|\\d{1,2}/\\d{4}|\\d{4}|present|current|now|till date)");
    private static final Pattern BULLET = Pattern.compile("^[•\\-*▪●◦·➢►✓>]+\\s*");

    public record Extracted(String text, String fontFamily, Double fontSize) {}

    public String extractText(MultipartFile file) {
        return extract(file).text();
    }

    public Extracted extract(MultipartFile file) {
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
        Map<String, Integer> fonts = new HashMap<>();
        Map<Double, Integer> sizes = new HashMap<>();
        try (InputStream in = file.getInputStream()) {
            if (name.endsWith(".pdf")) {
                try (PDDocument doc = Loader.loadPDF(file.getBytes())) {
                    PDFTextStripper s = new PDFTextStripper() {
                        @Override
                        protected void writeString(String text, List<TextPosition> positions) throws IOException {
                            for (TextPosition tp : positions) {
                                if (tp.getFont() != null && tp.getFont().getName() != null) fonts.merge(tp.getFont().getName(), 1, Integer::sum);
                                sizes.merge(Math.round(tp.getFontSizeInPt() * 2) / 2.0, 1, Integer::sum);
                            }
                            super.writeString(text, positions);
                        }
                    };
                    s.setSortByPosition(true);
                    String text = s.getText(doc);
                    return new Extracted(text, mapFont(top(fonts)), bodySize(sizes));
                }
            }
            if (name.endsWith(".docx")) {
                try (XWPFDocument doc = new XWPFDocument(in); XWPFWordExtractor ex = new XWPFWordExtractor(doc)) {
                    for (XWPFParagraph p : doc.getParagraphs()) {
                        for (XWPFRun r : p.getRuns()) {
                            int len = Optional.ofNullable(r.text()).orElse("").length();
                            if (len == 0) continue;
                            if (r.getFontFamily() != null) fonts.merge(r.getFontFamily(), len, Integer::sum);
                            if (r.getFontSizeAsDouble() != null) sizes.merge(r.getFontSizeAsDouble(), len, Integer::sum);
                        }
                    }
                    return new Extracted(ex.getText(), mapFont(top(fonts)), bodySize(sizes));
                }
            }
            if (name.endsWith(".txt") || name.endsWith(".md")) return new Extracted(new String(file.getBytes(), StandardCharsets.UTF_8), null, null);
        } catch (IOException e) {
            throw new ResponseStatusException(BAD_REQUEST, "Could not read file: " + e.getMessage());
        }
        throw new ResponseStatusException(BAD_REQUEST, "Unsupported file type. Upload PDF, DOCX or TXT.");
    }

    public Resume parse(Extracted ex) {
        Resume r = parse(ex.text());
        if (ex.fontFamily() != null) r.getLayout().setFontFamily(ex.fontFamily());
        if (ex.fontSize() != null) r.getLayout().setFontSize(ex.fontSize());
        return r;
    }

    private static <K> K top(Map<K, Integer> counts) {
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    private static Double bodySize(Map<Double, Integer> sizes) {
        Double s = top(sizes);
        return s == null ? null : Math.max(9, Math.min(12, s));
    }

    private static String mapFont(String raw) {
        if (raw == null) return null;
        String f = raw.toLowerCase(Locale.ROOT);
        for (String[] m : new String[][]{{"calibri", "Calibri"}, {"arial", "Arial"}, {"helvetica", "Helvetica"}, {"times", "Times New Roman"},
                {"georgia", "Georgia"}, {"garamond", "Garamond"}, {"cambria", "Cambria"}, {"verdana", "Verdana"}, {"tahoma", "Tahoma"}}) {
            if (f.contains(m[0])) return m[1];
        }
        return null;
    }

    public Resume parse(String text) {
        Resume r = new Resume();
        if (TextUtil.isBlank(text)) return r;
        List<String> lines = Arrays.stream(text.split("\\R")).map(String::trim).toList();

        Matcher m = TextUtil.EMAIL.matcher(text);
        if (m.find()) r.setEmail(m.group());
        m = TextUtil.PHONE.matcher(text);
        if (m.find()) r.setPhone(m.group().trim());
        m = TextUtil.LINKEDIN.matcher(text);
        if (m.find()) r.setLinkedin(m.group());

        Map<String, List<String>> sections = new LinkedHashMap<>();
        List<String> order = new ArrayList<>();
        String current = "header";
        sections.put(current, new ArrayList<>());
        for (String line : lines) {
            String key = sectionKey(line);
            if (key != null) {
                current = key;
                if (Resume.DEFAULT_ORDER.contains(key) && !order.contains(key)) order.add(key);
                sections.putIfAbsent(current, new ArrayList<>());
            } else if (!line.isEmpty()) {
                sections.get(current).add(line);
            }
        }

        List<String> header = sections.get("header");
        if (!header.isEmpty()) r.setFullName(header.get(0).split("[|,]")[0].trim());
        for (int i = 1; i < Math.min(header.size(), 4); i++) {
            String h = header.get(i);
            if (!TextUtil.EMAIL.matcher(h).find() && !TextUtil.PHONE.matcher(h).find() && h.length() < 60 && r.getTitle().isEmpty()) {
                r.setTitle(h);
            }
        }

        r.setSummary(String.join(" ", sections.getOrDefault("summary", List.of())).trim());
        LinkedHashMap<String, LinkedHashSet<String>> groups = new LinkedHashMap<>();
        for (String l : sections.getOrDefault("skills", List.of())) {
            String v = BULLET.matcher(l).replaceFirst("");
            String cat = "";
            int colon = v.indexOf(':');
            if (colon > 0 && colon <= 40) { cat = v.substring(0, colon).trim(); v = v.substring(colon + 1); }
            String key = cat;
            Arrays.stream(v.split("[,;|•]")).map(String::trim).filter(s -> !s.isEmpty() && s.length() < 50)
                    .forEach(s -> groups.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(s));
        }
        groups.entrySet().removeIf(e -> e.getValue().isEmpty());
        r.setSkillGroups(groups.entrySet().stream().map(e -> new Resume.SkillGroup(e.getKey(), new ArrayList<>(e.getValue())))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new)));
        r.setSkills(r.allSkills());
        order.addAll(Resume.DEFAULT_ORDER.stream().filter(s -> !order.contains(s)).toList());
        r.setSectionOrder(order);
        r.setExperience(parseExperience(sections.getOrDefault("experience", List.of())));
        r.setProjects(parseProjects(sections.getOrDefault("projects", List.of())));
        r.setEducation(parseEducation(sections.getOrDefault("education", List.of())));
        r.setCertifications(sections.getOrDefault("certifications", List.of()).stream()
                .map(l -> BULLET.matcher(l).replaceFirst("")).toList());
        r.setAwards(parseEntries(sections.getOrDefault("awards", List.of())));
        return r;
    }

    private String sectionKey(String line) {
        String l = line.toLowerCase(Locale.ROOT).replaceAll("[^a-z &]", "").trim();
        if (l.isEmpty() || l.length() > 35) return null;
        if (l.matches("(professional |career |executive )?(summary|profile|objective)|about me|career objective")) return "summary";
        if (l.matches("(technical |key |core )?(skills|competencies)( & tools| and tools)?|core competencies|technologies|tech stack")) return "skills";
        if (l.matches("(work |professional |relevant )?experience|employment( history)?|work history|career history")) return "experience";
        if (l.matches("(academic )?(education|qualifications)( & training)?|academic background")) return "education";
        if (l.matches("(key |personal |academic )?projects")) return "projects";
        if (l.matches("certifications?( & licenses)?|licenses|certificates|courses|training")) return "certifications";
        if (l.matches("(achievements|awards|accomplishments|honors)( & (awards|honors|achievements))?|awards and honors|honors and awards")) return "awards";
        if (l.matches("languages|interests|hobbies|volunteer.*|publications")) return "other";
        return null;
    }

    private List<Resume.Experience> parseExperience(List<String> lines) {
        List<Resume.Experience> out = new ArrayList<>();
        Resume.Experience cur = null;
        for (String line : lines) {
            boolean bullet = BULLET.matcher(line).find();
            if (bullet && cur != null) {
                cur.getBullets().add(BULLET.matcher(line).replaceFirst(""));
                continue;
            }
            Matcher d = DATE_RANGE.matcher(line);
            boolean looksHeader = !bullet && (d.find() || TextUtil.wordCount(line) <= 8);
            if (looksHeader && (cur == null || !cur.getBullets().isEmpty() || d.find(0) && !cur.getStartDate().isEmpty())) {
                cur = new Resume.Experience();
                out.add(cur);
            } else if (cur == null) {
                cur = new Resume.Experience();
                out.add(cur);
            }
            if (looksHeader) {
                Matcher dm = DATE_RANGE.matcher(line);
                String rest = line;
                if (dm.find()) {
                    cur.setStartDate(dm.group(1));
                    cur.setEndDate(dm.group(2).equalsIgnoreCase("current") || dm.group(2).equalsIgnoreCase("now") ? "Present" : capitalize(dm.group(2)));
                    rest = line.replace(dm.group(), "");
                }
                List<String> parts = Arrays.stream(rest.split("\\s+[|@–—]\\s+|\\s+-\\s+|,\\s+|\\s+at\\s+|\\t"))
                        .map(String::trim).filter(s -> !s.isEmpty()).toList();
                for (String p : parts) {
                    if (cur.getRole().isEmpty()) cur.setRole(p);
                    else if (cur.getCompany().isEmpty()) cur.setCompany(p);
                    else if (cur.getLocation().isEmpty()) cur.setLocation(p);
                }
            } else {
                cur.getBullets().add(line);
            }
        }
        return out;
    }

    private static final Pattern SINGLE_DATE = Pattern.compile(
            "(?i)((?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?\\s+\\d{4}|\\b(19|20)\\d{2}\\b)");

    private List<Resume.Project> parseProjects(List<String> lines) {
        return parseEntries(lines).stream().map(a -> {
            Resume.Project p = new Resume.Project();
            p.setName(ResumeTextRenderer.join(" - ", a.getTitle(), a.getOrganization()));
            p.setDate(a.getDate());
            p.setDescription(a.getDescription());
            return p;
        }).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    private List<Resume.Award> parseEntries(List<String> lines) {
        List<Resume.Award> out = new ArrayList<>();
        Resume.Award cur = null;
        for (String line : lines) {
            boolean bullet = BULLET.matcher(line).find();
            String text = BULLET.matcher(line).replaceFirst("").trim();
            if (!bullet && (cur == null || !cur.getDescription().isEmpty()) && TextUtil.wordCount(text) <= 12) {
                cur = new Resume.Award();
                Matcher d = DATE_RANGE.matcher(text);
                Matcher s = SINGLE_DATE.matcher(text);
                if (d.find()) { cur.setDate(d.group()); text = text.replace(d.group(), ""); }
                else if (s.find()) { cur.setDate(s.group()); text = text.replace(s.group(), ""); }
                String[] parts = Arrays.stream(text.split("\\s+[|–—-]\\s+|,\\s+|\\s*\\|\\s*"))
                        .map(String::trim).filter(x -> !x.isEmpty()).toArray(String[]::new);
                if (parts.length > 0) cur.setTitle(parts[0]);
                if (parts.length > 1) cur.setOrganization(parts[1]);
                out.add(cur);
            } else {
                if (cur == null) { cur = new Resume.Award(); out.add(cur); }
                cur.setDescription((cur.getDescription() + " " + text).trim());
            }
        }
        return out;
    }

    private List<Resume.Education> parseEducation(List<String> lines) {
        List<Resume.Education> out = new ArrayList<>();
        Resume.Education cur = null;
        for (String line : lines) {
            String l = BULLET.matcher(line).replaceFirst("");
            boolean isDegree = l.matches("(?i).*\\b(bachelor|master|b\\.?tech|m\\.?tech|b\\.?e\\b|b\\.?sc|m\\.?sc|mba|bca|mca|ph\\.?d|diploma|associate|b\\.?s\\b|m\\.?s\\b|b\\.?a\\b|m\\.?a\\b|high school|12th|10th).*");
            if (cur == null || isDegree && !cur.getDegree().isEmpty()) {
                cur = new Resume.Education();
                out.add(cur);
            }
            Matcher dm = DATE_RANGE.matcher(l);
            if (dm.find()) {
                cur.setStartDate(dm.group(1));
                cur.setEndDate(capitalize(dm.group(2)));
                l = l.replace(dm.group(), "").trim();
            }
            Matcher g = Pattern.compile("(?i)(gpa|cgpa|percentage|grade)\\s*[:\\-]?\\s*[\\d.]+(\\s*/\\s*[\\d.]+)?%?").matcher(l);
            if (g.find()) { cur.setGrade(g.group()); l = l.replace(g.group(), "").trim(); }
            l = l.replaceAll("^[|,\\s-]+|[|,\\s-]+$", "");
            if (l.isEmpty()) continue;
            if (isDegree && cur.getDegree().isEmpty()) {
                String[] parts = l.split("\\s+[|–—]\\s+|\\s+-\\s+|,\\s+(?=[A-Z])", 2);
                cur.setDegree(parts[0].trim());
                if (parts.length > 1) cur.setInstitution(parts[1].trim());
            } else if (cur.getInstitution().isEmpty()) cur.setInstitution(l);
            else if (cur.getLocation().isEmpty()) cur.setLocation(l);
        }
        return out;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
