package com.atsresume.service;

import com.atsresume.model.Resume;
import com.lowagie.text.*;
import com.lowagie.text.Document;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import com.lowagie.text.pdf.draw.VerticalPositionMark;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static com.atsresume.service.ResumeTextRenderer.*;
import static com.atsresume.service.TextUtil.isBlank;

@Service
public class ExportService {

    private static final Color DARK = new Color(33, 33, 33);
    private static final Font NAME = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, DARK);
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA, 11.5f, DARK);
    private static final Font SMALL = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, DARK);
    private static final Font HEADING = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11.5f, DARK);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10.5f, DARK);
    private static final Font BODY = FontFactory.getFont(FontFactory.HELVETICA, 10.5f, DARK);
    private static final Font ITALIC = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10f, DARK);

    public byte[] toPdf(Resume r) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 45, 45, 40, 40);
        PdfWriter.getInstance(doc, out);
        doc.addTitle(isBlank(r.getFullName()) ? "Resume" : r.getFullName() + " - Resume");
        doc.addAuthor(r.getFullName());
        doc.open();

        center(doc, r.getFullName(), NAME, 2);
        center(doc, r.getTitle(), TITLE, 2);
        center(doc, contactLine(r), SMALL, 4);

        if (!isBlank(r.getSummary())) {
            heading(doc, "PROFESSIONAL SUMMARY");
            doc.add(para(r.getSummary(), BODY, 2));
        }
        if (!r.getSkills().isEmpty()) {
            heading(doc, "SKILLS");
            doc.add(para(String.join(", ", r.getSkills()), BODY, 2));
        }
        if (!r.getExperience().isEmpty()) {
            heading(doc, "PROFESSIONAL EXPERIENCE");
            for (Resume.Experience e : r.getExperience()) {
                splitLine(doc, join(", ", e.getRole(), e.getCompany()), BOLD, dates(e.getStartDate(), e.getEndDate()), BOLD);
                if (!isBlank(e.getLocation())) doc.add(para(e.getLocation(), ITALIC, 0));
                bullets(doc, e.getBullets());
            }
        }
        if (!r.getProjects().isEmpty()) {
            heading(doc, "PROJECTS");
            for (Resume.Project p : r.getProjects()) {
                splitLine(doc, join(" | ", p.getName(), p.getTechnologies()), BOLD, p.getLink(), SMALL);
                bullets(doc, p.getBullets());
            }
        }
        if (!r.getEducation().isEmpty()) {
            heading(doc, "EDUCATION");
            for (Resume.Education e : r.getEducation()) {
                splitLine(doc, join(", ", e.getDegree(), e.getInstitution()), BOLD, dates(e.getStartDate(), e.getEndDate()), BOLD);
                String sub = join(" | ", e.getLocation(), e.getGrade());
                if (!sub.isEmpty()) doc.add(para(sub, ITALIC, 2));
            }
        }
        if (!r.getCertifications().isEmpty()) {
            heading(doc, "CERTIFICATIONS");
            bullets(doc, r.getCertifications());
        }
        doc.close();
        return out.toByteArray();
    }

    private void center(Document doc, String text, Font f, float after) {
        if (isBlank(text)) return;
        Paragraph p = para(text, f, after);
        p.setAlignment(Element.ALIGN_CENTER);
        doc.add(p);
    }

    private Paragraph para(String text, Font f, float after) {
        Paragraph p = new Paragraph(text.trim(), f);
        p.setLeading(f.getSize() * 1.3f);
        p.setSpacingAfter(after);
        return p;
    }

    private void heading(Document doc, String text) {
        Paragraph p = new Paragraph(text, HEADING);
        p.setSpacingBefore(8);
        doc.add(p);
        LineSeparator ls = new LineSeparator(0.7f, 100, DARK, Element.ALIGN_CENTER, -2);
        doc.add(new Chunk(ls));
        doc.add(new Paragraph(" ", FontFactory.getFont(FontFactory.HELVETICA, 3)));
    }

    private void splitLine(Document doc, String left, Font lf, String right, Font rf) {
        Paragraph p = new Paragraph();
        p.setSpacingBefore(3);
        p.add(new Chunk(left, lf));
        if (!isBlank(right)) {
            p.add(new Chunk(new VerticalPositionMark()));
            p.add(new Chunk(right, rf));
        }
        doc.add(p);
    }

    private void bullets(Document doc, List<String> items) {
        com.lowagie.text.List list = new com.lowagie.text.List(false, 12);
        list.setListSymbol(new Chunk("\u2022", BODY));
        items.stream().filter(s -> !isBlank(s)).forEach(s -> {
            ListItem li = new ListItem(s.trim(), BODY);
            li.setLeading(BODY.getSize() * 1.3f);
            list.add(li);
        });
        if (!list.isEmpty()) doc.add(list);
        doc.add(new Paragraph(" ", FontFactory.getFont(FontFactory.HELVETICA, 3)));
    }

    public byte[] toDocx(Resume r) {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            run(centered(doc), r.getFullName(), 18, true, false);
            run(centered(doc), r.getTitle(), 12, false, false);
            run(centered(doc), contactLine(r), 10, false, false);

            if (!isBlank(r.getSummary())) {
                heading(doc, "PROFESSIONAL SUMMARY");
                run(doc.createParagraph(), r.getSummary(), 11, false, false);
            }
            if (!r.getSkills().isEmpty()) {
                heading(doc, "SKILLS");
                run(doc.createParagraph(), String.join(", ", r.getSkills()), 11, false, false);
            }
            if (!r.getExperience().isEmpty()) {
                heading(doc, "PROFESSIONAL EXPERIENCE");
                for (Resume.Experience e : r.getExperience()) {
                    XWPFParagraph p = doc.createParagraph();
                    p.setSpacingAfter(0);
                    run(p, join(", ", e.getRole(), e.getCompany()), 11, true, false);
                    String d = dates(e.getStartDate(), e.getEndDate());
                    if (!d.isEmpty()) run(p, "  |  " + d, 11, true, false);
                    if (!isBlank(e.getLocation())) run(spaced(doc, 0), e.getLocation(), 10, false, true);
                    bullets(doc, e.getBullets());
                }
            }
            if (!r.getProjects().isEmpty()) {
                heading(doc, "PROJECTS");
                for (Resume.Project pr : r.getProjects()) {
                    XWPFParagraph p = spaced(doc, 0);
                    run(p, join(" | ", pr.getName(), pr.getTechnologies(), pr.getLink()), 11, true, false);
                    bullets(doc, pr.getBullets());
                }
            }
            if (!r.getEducation().isEmpty()) {
                heading(doc, "EDUCATION");
                for (Resume.Education e : r.getEducation()) {
                    XWPFParagraph p = spaced(doc, 0);
                    run(p, join(", ", e.getDegree(), e.getInstitution()), 11, true, false);
                    String d = dates(e.getStartDate(), e.getEndDate());
                    if (!d.isEmpty()) run(p, "  |  " + d, 11, true, false);
                    String sub = join(" | ", e.getLocation(), e.getGrade());
                    if (!sub.isEmpty()) run(spaced(doc, 120), sub, 10, false, true);
                }
            }
            if (!r.getCertifications().isEmpty()) {
                heading(doc, "CERTIFICATIONS");
                bullets(doc, r.getCertifications());
            }
            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private XWPFParagraph centered(XWPFDocument doc) {
        XWPFParagraph p = spaced(doc, 40);
        p.setAlignment(ParagraphAlignment.CENTER);
        return p;
    }

    private XWPFParagraph spaced(XWPFDocument doc, int after) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingAfter(after);
        return p;
    }

    private void heading(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(200);
        p.setSpacingAfter(80);
        p.setBorderBottom(Borders.SINGLE);
        run(p, text, 12, true, false);
    }

    private void bullets(XWPFDocument doc, List<String> items) {
        items.stream().filter(s -> !isBlank(s)).forEach(s -> {
            XWPFParagraph p = spaced(doc, 20);
            p.setIndentationLeft(360);
            p.setIndentationHanging(220);
            run(p, "\u2022  " + s.trim(), 11, false, false);
        });
        spaced(doc, 60);
    }

    private void run(XWPFParagraph p, String text, int size, boolean bold, boolean italic) {
        if (isBlank(text)) return;
        XWPFRun r = p.createRun();
        r.setFontFamily("Calibri");
        r.setFontSize(size);
        r.setBold(bold);
        r.setItalic(italic);
        r.setText(text.trim());
    }
}
