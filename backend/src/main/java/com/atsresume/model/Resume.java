package com.atsresume.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class Resume {
    private String fullName = "";
    private String title = "";
    private String email = "";
    private String phone = "";
    private String location = "";
    private String linkedin = "";
    private String website = "";
    private String summary = "";
    private List<String> skills = new ArrayList<>();
    private List<Experience> experience = new ArrayList<>();
    private List<Education> education = new ArrayList<>();
    private List<Project> projects = new ArrayList<>();
    private List<String> certifications = new ArrayList<>();
    private List<String> sectionOrder = new ArrayList<>(DEFAULT_ORDER);
    private List<SkillGroup> skillGroups = new ArrayList<>();
    private Layout layout = new Layout();

    public static final List<String> DEFAULT_ORDER =
            List.of("summary", "skills", "experience", "projects", "education", "certifications", "awards");

    public List<String> allSkills() {
        if (skillGroups.isEmpty()) return skills;
        LinkedHashSet<String> out = new LinkedHashSet<>();
        skillGroups.forEach(g -> g.getItems().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).forEach(out::add));
        return new ArrayList<>(out);
    }

    public List<String> orderedSections() {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        sectionOrder.stream().filter(s -> DEFAULT_ORDER.contains(s) || customSection(s) != null).forEach(out::add);
        out.addAll(DEFAULT_ORDER);
        customSections.forEach(c -> out.add("custom-" + c.getId()));
        return new ArrayList<>(out);
    }

    public static class SkillGroup {
        private String category = "";
        private List<String> items = new ArrayList<>();

        public SkillGroup() {}
        public SkillGroup(String category, List<String> items) { this.category = category; this.items = new ArrayList<>(items); }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category == null ? "" : category; }
        public List<String> getItems() { return items; }
        public void setItems(List<String> items) { this.items = items == null ? new ArrayList<>() : items; }
    }

    public static class Layout {
        private String fontFamily = "Calibri";
        private double fontSize = 10.5;
        private double margin = 0.6;
        private double lineHeight = 1.15;
        private double paragraphSpacing = 2;
        private double sectionSpacing = 8;
        private String headerAlign = "center";
        private String bodyAlign = "left";
        private String skillsStyle = "inline";
        private double skillSpaceAbove = 2;
        private double skillSpaceBelow = 0;

        public String getFontFamily() { return fontFamily; }
        public void setFontFamily(String v) { fontFamily = v; }
        public double getFontSize() { return fontSize; }
        public void setFontSize(double v) { fontSize = clamp(v, 8, 14); }
        public double getMargin() { return margin; }
        public void setMargin(double v) { margin = clamp(v, 0.3, 1.5); }
        public double getLineHeight() { return lineHeight; }
        public void setLineHeight(double v) { lineHeight = clamp(v, 1, 2); }
        public double getParagraphSpacing() { return paragraphSpacing; }
        public void setParagraphSpacing(double v) { paragraphSpacing = clamp(v, 0, 24); }
        public double getSectionSpacing() { return sectionSpacing; }
        public void setSectionSpacing(double v) { sectionSpacing = clamp(v, 0, 36); }
        public String getHeaderAlign() { return headerAlign; }
        public void setHeaderAlign(String v) { headerAlign = v; }
        public String getBodyAlign() { return bodyAlign; }
        public void setBodyAlign(String v) { bodyAlign = v; }
        public String getSkillsStyle() { return skillsStyle; }
        public void setSkillsStyle(String v) { skillsStyle = v; }
        public double getSkillSpaceAbove() { return skillSpaceAbove; }
        public void setSkillSpaceAbove(double v) { skillSpaceAbove = clamp(v, 0, 24); }
        public double getSkillSpaceBelow() { return skillSpaceBelow; }
        public void setSkillSpaceBelow(double v) { skillSpaceBelow = clamp(v, 0, 24); }

        private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }
    }

    public List<String> getSectionOrder() { return sectionOrder; }
    public void setSectionOrder(List<String> v) { sectionOrder = v == null ? new ArrayList<>(DEFAULT_ORDER) : v; }
    public List<SkillGroup> getSkillGroups() { return skillGroups; }
    public void setSkillGroups(List<SkillGroup> v) { skillGroups = v == null ? new ArrayList<>() : v; }
    public Layout getLayout() { return layout; }
    public void setLayout(Layout v) { layout = v == null ? new Layout() : v; }

    public static class Experience {
        private String role = "";
        private String company = "";
        private String location = "";
        private String startDate = "";
        private String endDate = "";
        private List<String> bullets = new ArrayList<>();

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getCompany() { return company; }
        public void setCompany(String company) { this.company = company; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getStartDate() { return startDate; }
        public void setStartDate(String startDate) { this.startDate = startDate; }
        public String getEndDate() { return endDate; }
        public void setEndDate(String endDate) { this.endDate = endDate; }
        public List<String> getBullets() { return bullets; }
        public void setBullets(List<String> bullets) { this.bullets = bullets == null ? new ArrayList<>() : bullets; }
    }

    public static class Education {
        private String degree = "";
        private String institution = "";
        private String location = "";
        private String startDate = "";
        private String endDate = "";
        private String grade = "";

        public String getDegree() { return degree; }
        public void setDegree(String degree) { this.degree = degree; }
        public String getInstitution() { return institution; }
        public void setInstitution(String institution) { this.institution = institution; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getStartDate() { return startDate; }
        public void setStartDate(String startDate) { this.startDate = startDate; }
        public String getEndDate() { return endDate; }
        public void setEndDate(String endDate) { this.endDate = endDate; }
        public String getGrade() { return grade; }
        public void setGrade(String grade) { this.grade = grade; }
    }

    public static class Project {
        private String name = "";
        private String date = "";
        private String description = "";

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDate() { return date; }
        public void setDate(String date) { this.date = date == null ? "" : date; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description == null ? "" : description; }
        public void setBullets(List<String> bullets) {
            if (description.isBlank() && bullets != null) description = String.join(" ", bullets.stream().filter(b -> b != null && !b.isBlank()).map(String::trim).toList());
        }
    }

    public static class Award {
        private String title = "";
        private String organization = "";
        private String date = "";
        private String description = "";

        public String getTitle() { return title; }
        public void setTitle(String v) { title = v == null ? "" : v; }
        public String getOrganization() { return organization; }
        public void setOrganization(String v) { organization = v == null ? "" : v; }
        public String getDate() { return date; }
        public void setDate(String v) { date = v == null ? "" : v; }
        public String getDescription() { return description; }
        public void setDescription(String v) { description = v == null ? "" : v; }
    }

    public static class CustomSection {
        private String id = "";
        private String title = "";
        private List<Award> items = new ArrayList<>();
        private java.util.Map<String, String> labels = new java.util.LinkedHashMap<>();

        public java.util.Map<String, String> getLabels() { return labels; }
        public void setLabels(java.util.Map<String, String> v) { labels = v == null ? new java.util.LinkedHashMap<>() : v; }
        public String getId() { return id; }
        public void setId(String v) { id = v == null ? "" : v; }
        public String getTitle() { return title; }
        public void setTitle(String v) { title = v == null ? "" : v; }
        public List<Award> getItems() { return items; }
        public void setItems(List<Award> v) { items = v == null ? new ArrayList<>() : v; }
    }

    private List<Award> awards = new ArrayList<>();
    private List<CustomSection> customSections = new ArrayList<>();

    public List<Award> getAwards() { return awards; }
    public void setAwards(List<Award> v) { awards = v == null ? new ArrayList<>() : v; }
    public List<CustomSection> getCustomSections() { return customSections; }
    public void setCustomSections(List<CustomSection> v) { customSections = v == null ? new ArrayList<>() : v; }

    public CustomSection customSection(String key) {
        return customSections.stream().filter(c -> key.equals("custom-" + c.getId())).findFirst().orElse(null);
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getLinkedin() { return linkedin; }
    public void setLinkedin(String linkedin) { this.linkedin = linkedin; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills == null ? new ArrayList<>() : skills; }
    public List<Experience> getExperience() { return experience; }
    public void setExperience(List<Experience> experience) { this.experience = experience == null ? new ArrayList<>() : experience; }
    public List<Education> getEducation() { return education; }
    public void setEducation(List<Education> education) { this.education = education == null ? new ArrayList<>() : education; }
    public List<Project> getProjects() { return projects; }
    public void setProjects(List<Project> projects) { this.projects = projects == null ? new ArrayList<>() : projects; }
    public List<String> getCertifications() { return certifications; }
    public void setCertifications(List<String> certifications) { this.certifications = certifications == null ? new ArrayList<>() : certifications; }
}
