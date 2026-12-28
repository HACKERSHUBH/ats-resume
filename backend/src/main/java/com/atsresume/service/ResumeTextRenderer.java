package com.atsresume.service;

import com.atsresume.model.Resume;

import java.util.List;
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
        if (!TextUtil.isBlank(r.getSummary())) {
            sb.append("\nPROFESSIONAL SUMMARY\n").append(r.getSummary().trim()).append('\n');
        }
        if (!r.getSkills().isEmpty()) {
            sb.append("\nSKILLS\n").append(String.join(", ", r.getSkills())).append('\n');
        }
        if (!r.getExperience().isEmpty()) {
            sb.append("\nPROFESSIONAL EXPERIENCE\n");
            for (Resume.Experience e : r.getExperience()) {
                line(sb, join(" | ", e.getRole(), e.getCompany(), e.getLocation(), dates(e.getStartDate(), e.getEndDate())));
                bullets(sb, e.getBullets());
            }
        }
        if (!r.getProjects().isEmpty()) {
            sb.append("\nPROJECTS\n");
            for (Resume.Project p : r.getProjects()) {
                line(sb, join(" | ", p.getName(), p.getTechnologies(), p.getLink()));
                bullets(sb, p.getBullets());
            }
        }
        if (!r.getEducation().isEmpty()) {
            sb.append("\nEDUCATION\n");
            for (Resume.Education e : r.getEducation()) {
                line(sb, join(" | ", e.getDegree(), e.getInstitution(), e.getLocation(),
                        dates(e.getStartDate(), e.getEndDate()), e.getGrade()));
            }
        }
        if (!r.getCertifications().isEmpty()) {
            sb.append("\nCERTIFICATIONS\n");
            bullets(sb, r.getCertifications());
        }
        return sb.toString();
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
