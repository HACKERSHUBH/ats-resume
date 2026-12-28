package com.atsresume;

import com.atsresume.model.Dtos.*;
import com.atsresume.model.Resume;
import com.atsresume.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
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
        System.out.println("BEFORE=" + t.before().overallScore() + " AFTER=" + t.after().overallScore() + " " + t.after().breakdown());
        System.out.println(t.changes());
        System.out.println(t.resume().getSummary());
    }
}
