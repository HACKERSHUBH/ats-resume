package com.atsresume;

import com.atsresume.model.Dtos.*;
import com.atsresume.model.Resume;
import com.atsresume.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "app.proofread.enabled=false")
class ApiTest {

    static final String JD = """
            Senior Java Developer
            We are looking for a Senior Java Developer to build scalable microservices.
            Requirements:
            - Must have 5+ years with Java, Spring Boot and REST APIs
            - Experience with Kafka, Docker and Kubernetes is required
            - Familiarity with AWS and CI/CD pipelines
            - Angular experience is a plus
            Build scalable microservices and collaborate with product teams on scalable distributed systems.
            """;

    static final String RESUME = """
            John Doe
            Software Engineer
            john.doe@email.com | +1 555 123 4567 | linkedin.com/in/johndoe

            SUMMARY
            Software engineer with years of experience building web applications.

            SKILLS
            Java, Spring Boot, MySQL, Docker, Git

            EXPERIENCE
            Software Engineer | Acme Corp | Jan 2019 - Present
            • Responsible for developing REST APIs used by 2M users
            • Worked on migrating monolith to microservices, cutting latency by 40%
            • Helped the team with code reviews

            EDUCATION
            B.Tech Computer Science | XYZ University | 2014 - 2018
            """;

    @Autowired AtsScoringService scoring;
    @Autowired TailorService tailor;
    @Autowired ResumeParserService parser;
    @Autowired ExportService export;

    @Test
    void scoresAndTailors() {
        AtsReport r = scoring.score(RESUME, JD);
        assertTrue(r.overallScore() > 0 && r.overallScore() <= 100);
        assertTrue(r.matchedSkills().contains("Java"));
        assertTrue(r.missingSkills().contains("Kafka"));
        assertEquals("Senior Java Developer", r.detectedJobTitle());

        Resume parsed = parser.parse(RESUME);
        assertEquals("John Doe", parsed.getFullName());
        assertEquals(1, parsed.getExperience().size());
        assertEquals(3, parsed.getExperience().get(0).getBullets().size());
        assertEquals(1, parsed.getEducation().size());

        TailorResponse t = tailor.tailor(new TailorRequest(RESUME, null, JD, List.of("Kafka", "Kubernetes"), null));
        assertTrue(t.after().overallScore() > t.before().overallScore());
        assertTrue(t.resume().getSkills().contains("Kafka"));
        assertTrue(t.resume().getExperience().get(0).getBullets().stream().anyMatch(b -> b.startsWith("Developed REST")));

        assertTrue(export.toPdf(t.resume()).length > 500);
        assertTrue(export.toDocx(t.resume()).length > 500);
    }

    @Autowired ProofreadService proofreader;

    @Test
    void preservesOrderGroupsAndLayout() {
        String text = """
                Jane Roe
                jane@x.com | +1 555 111 2222
                EDUCATION
                B.S. Computer Science | MIT | 2015 - 2019
                TECHNICAL SKILLS
                Languages: Java, Python
                Cloud: AWS, Docker
                EXPERIENCE
                Engineer | Foo Inc | Jan 2020 - Present
                • Developed APIs serving 1M users
                """;
        Resume r = parser.parse(text);
        assertEquals(List.of("education", "skills", "experience"), r.getSectionOrder().subList(0, 3));
        assertEquals(2, r.getSkillGroups().size());
        assertEquals("Languages", r.getSkillGroups().get(0).getCategory());
        assertEquals(List.of("Java", "Python", "AWS", "Docker"), r.getSkills());

        String rendered = ResumeTextRenderer.toText(r);
        assertTrue(rendered.indexOf("EDUCATION") < rendered.indexOf("SKILLS"));
        assertTrue(rendered.contains("Languages: Java, Python"));

        r.getLayout().setSkillsStyle("stacked");
        r.getLayout().setFontFamily("Georgia");
        assertTrue(export.toPdf(r).length > 500);
        assertTrue(export.toDocx(r).length > 500);

        TailorResponse t = tailor.tailor(new TailorRequest(null, r, JD, List.of("Kafka"), null));
        assertTrue(t.resume().getSkillGroups().stream().anyMatch(g -> g.getItems().contains("Kafka")));
        assertEquals(r.getSectionOrder(), t.resume().getSectionOrder());
    }

    @Test
    void handlesProjectsAwardsAndCustomSections() {
        String text = """
                Sam Lee
                sam@x.com | +1 555 333 4444
                PROJECTS
                Rate Limiter | Mar 2024
                Built a distributed rate limiter used by 300+ developers.
                AWARDS
                Employee of the Year | Acme Corp | 2023
                Recognized for leading the cloud migration.
                """;
        Resume r = parser.parse(text);
        assertEquals("Rate Limiter", r.getProjects().get(0).getName());
        assertEquals("Mar 2024", r.getProjects().get(0).getDate());
        assertTrue(r.getProjects().get(0).getDescription().startsWith("Built a distributed"));
        Resume.Award a = r.getAwards().get(0);
        assertEquals("Employee of the Year", a.getTitle());
        assertEquals("Acme Corp", a.getOrganization());
        assertEquals("2023", a.getDate());

        Resume.CustomSection c = new Resume.CustomSection();
        c.setId("v1");
        c.setTitle("Volunteer Experience");
        Resume.Award item = new Resume.Award();
        item.setTitle("Mentor");
        item.setDescription("Taught coding to 40 students.");
        c.setItems(new java.util.ArrayList<>(List.of(item)));
        r.setCustomSections(new java.util.ArrayList<>(List.of(c)));
        r.setSectionOrder(new java.util.ArrayList<>(List.of("custom-v1", "awards", "projects")));

        String rendered = ResumeTextRenderer.toText(r);
        assertTrue(rendered.indexOf("VOLUNTEER EXPERIENCE") < rendered.indexOf("AWARDS"));
        assertTrue(rendered.indexOf("AWARDS") < rendered.indexOf("PROJECTS"));
        assertTrue(export.toPdf(r).length > 500);
        assertTrue(export.toDocx(r).length > 500);
    }

    @Test
    void proofreadsWithoutTouchingTechTerms() {
        Resume r = new Resume();
        r.setSummary("experienced engineer with strong managment skills , i led the the team.");
        r.setSkillGroups(new java.util.ArrayList<>(List.of(new Resume.SkillGroup("", List.of("Kubernetes")))));
        List<ProofreadService.Correction> c = proofreader.check(r);
        List<String> reps = c.stream().map(ProofreadService.Correction::replacement).toList();
        assertTrue(reps.contains("Experienced"));
        assertTrue(reps.contains("management"));
        assertTrue(reps.contains("I"));
        assertTrue(reps.contains("the"));
        assertTrue(reps.contains(","));
    }
}
