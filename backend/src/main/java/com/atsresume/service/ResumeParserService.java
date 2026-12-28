package com.atsresume.service;

import com.atsresume.model.Resume;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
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

    public String extractText(MultipartFile file) {
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase(Locale.ROOT);
        try (InputStream in = file.getInputStream()) {
            if (name.endsWith(".pdf")) {
                try (PDDocument doc = Loader.loadPDF(file.getBytes())) {
                    PDFTextStripper s = new PDFTextStripper();
                    s.setSortByPosition(true);
                    return s.getText(doc);
                }
            }
            if (name.endsWith(".docx")) {
                try (XWPFDocument doc = new XWPFDocument(in); XWPFWordExtractor ex = new XWPFWordExtractor(doc)) {
                    return ex.getText();
                }
            }
            if (name.endsWith(".txt") || name.endsWith(".md")) return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ResponseStatusException(BAD_REQUEST, "Could not read file: " + e.getMessage());
        }
        throw new ResponseStatusException(BAD_REQUEST, "Unsupported file type. Upload PDF, DOCX or TXT.");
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
        String current = "header";
        sections.put(current, new ArrayList<>());
        for (String line : lines) {
            String key = sectionKey(line);
            if (key != null) {
                current = key;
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
        List<String> skills = new ArrayList<>();
        for (String l : sections.getOrDefault("skills", List.of())) {
            String v = BULLET.matcher(l).replaceFirst("");
            if (v.contains(":")) v = v.substring(v.indexOf(':') + 1);
            Arrays.stream(v.split("[,;|•]")).map(String::trim).filter(s -> !s.isEmpty() && s.length() < 50).forEach(skills::add);
        }
        r.setSkills(new ArrayList<>(new LinkedHashSet<>(skills)));
        r.setExperience(parseExperience(sections.getOrDefault("experience", List.of())));
        r.setProjects(parseProjects(sections.getOrDefault("projects", List.of())));
        r.setEducation(parseEducation(sections.getOrDefault("education", List.of())));
        r.setCertifications(sections.getOrDefault("certifications", List.of()).stream()
                .map(l -> BULLET.matcher(l).replaceFirst("")).toList());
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
        if (l.matches("achievements|awards|accomplishments|honors|languages|interests|hobbies|volunteer.*|publications")) return "other";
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

    private List<Resume.Project> parseProjects(List<String> lines) {
        List<Resume.Project> out = new ArrayList<>();
        Resume.Project cur = null;
        for (String line : lines) {
            boolean bullet = BULLET.matcher(line).find();
            if (!bullet && (cur == null || !cur.getBullets().isEmpty()) && TextUtil.wordCount(line) <= 12) {
                cur = new Resume.Project();
                String[] parts = line.split("\\s+[|–—-]\\s+", 2);
                cur.setName(parts[0].trim());
                if (parts.length > 1) cur.setTechnologies(parts[1].trim());
                out.add(cur);
            } else {
                if (cur == null) { cur = new Resume.Project(); out.add(cur); }
                cur.getBullets().add(BULLET.matcher(line).replaceFirst(""));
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
