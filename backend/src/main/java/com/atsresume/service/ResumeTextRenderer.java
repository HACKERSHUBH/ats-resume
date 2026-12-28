package com.atsresume.service;

import com.atsresume.model.Resume;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ResumeTextRenderer {
    private ResumeTextRenderer() {}

    public static String contactLine(Resume r) {
        return Stream.of(r.getEmail(), r.getPhone(), r.getLocation(), r.getLinkedin(), r.getWebsite())
                .filter(s -> !TextUtil.isBlank(s)).collect(Collectors.joining(" | "));
    }

    public static String dates(String start, String end) {
        if (TextUtil.isBlank(start) && TextUtil.isBlank(end)) return "";
        if (TextUtil.isBlank(start)) return end;
        return start + " - " + (TextUtil.isBlank(end) ? "Present" : end);
    }

    public static String toText(Resume r) {
        StringBuilder sb = new StringBuilder();
        line(sb, r.getFullName());
        line(sb, r.getTitle());
        line(sb, contactLine(r));
        for (String s : r.orderedSections()) {
            switch (s) {
                case "summary" -> {
                    if (!TextUtil.isBlank(r.getSummary())) sb.append("\nPROFESSIONAL SUMMARY\n").append(r.getSummary().trim()).append('\n');
                }
                case "skills" -> {
                    List<String[]> lines = skillLines(r);
                    if (!lines.isEmpty()) {
                        sb.append("\nSKILLS\n");
                        lines.forEach(l -> sb.append(l[0].isEmpty() ? l[1] : l[0] + ": " + l[1]).append('\n'));
                    }
                }
                case "experience" -> {
                    if (r.getExperience().stream().anyMatch(e -> !TextUtil.isBlank(e.getRole()) || !TextUtil.isBlank(e.getCompany()))) {
                        sb.append("\nPROFESSIONAL EXPERIENCE\n");
                        for (Resume.Experience e : r.getExperience()) {
                            line(sb, join(" | ", e.getRole(), e.getCompany(), e.getLocation(), dates(e.getStartDate(), e.getEndDate())));
                            bullets(sb, e.getBullets());
                        }
                    }
                }
                case "projects" -> {
                    if (r.getProjects().stream().anyMatch(p -> !TextUtil.isBlank(p.getName()))) {
                        sb.append("\nPROJECTS\n");
                        for (Resume.Project p : r.getProjects()) {
                            line(sb, join(" | ", p.getName(), p.getDate()));
                            line(sb, p.getDescription());
                        }
                    }
                }
                case "education" -> {
                    if (r.getEducation().stream().anyMatch(e -> !TextUtil.isBlank(e.getDegree()) || !TextUtil.isBlank(e.getInstitution()))) {
                        sb.append("\nEDUCATION\n");
                        for (Resume.Education e : r.getEducation()) {
                            line(sb, join(" | ", e.getDegree(), e.getInstitution(), e.getLocation(),
                                    dates(e.getStartDate(), e.getEndDate()), e.getGrade()));
                        }
                    }
                }
                case "certifications" -> {
                    if (r.getCertifications().stream().anyMatch(c -> !TextUtil.isBlank(c))) {
                        sb.append("\nCERTIFICATIONS\n");
                        bullets(sb, r.getCertifications());
                    }
                }
                case "awards" -> items(sb, "AWARDS", r.getAwards());
                default -> {
                    Resume.CustomSection c = r.customSection(s);
                    if (c != null) items(sb, c.getTitle().toUpperCase(), c.getItems());
                }
            }
        }
        return sb.toString();
    }

    public static boolean hasItems(List<Resume.Award> items) {
        return items.stream().anyMatch(a -> !TextUtil.isBlank(a.getTitle()) || !TextUtil.isBlank(a.getDescription()));
    }

    private static void items(StringBuilder sb, String heading, List<Resume.Award> items) {
        if (TextUtil.isBlank(heading) || !hasItems(items)) return;
        sb.append('\n').append(heading).append('\n');
        for (Resume.Award a : items) {
            line(sb, join(" | ", a.getTitle(), a.getOrganization(), a.getDate()));
            line(sb, a.getDescription());
        }
    }

    public static List<String[]> skillLines(Resume r) {
        if (r.getSkillGroups().isEmpty()) {
            List<String> items = clean(r.getSkills());
            return items.isEmpty() ? List.of() : List.<String[]>of(new String[]{"", String.join(", ", items)});
        }
        return r.getSkillGroups().stream()
                .map(g -> new String[]{Optional.ofNullable(g.getCategory()).orElse("").trim(), String.join(", ", clean(g.getItems()))})
                .filter(l -> !l[1].isEmpty())
                .toList();
    }

    public static List<String> clean(List<String> items) {
        return items.stream().filter(s -> !TextUtil.isBlank(s)).map(s -> s.trim().replaceAll("\\s+", " ")).toList();
    }

    public static String join(String sep, String... parts) {
        return Stream.of(parts).filter(s -> !TextUtil.isBlank(s)).map(String::trim).collect(Collectors.joining(sep));
    }

    private static void line(StringBuilder sb, String s) {
        if (!TextUtil.isBlank(s)) sb.append(s.trim()).append('\n');
    }

    private static void bullets(StringBuilder sb, List<String> items) {
        items.stream().filter(b -> !TextUtil.isBlank(b)).forEach(b -> sb.append("• ").append(b.trim()).append('\n'));
    }
}
