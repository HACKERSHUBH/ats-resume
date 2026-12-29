package com.atsresume.service;

import com.atsresume.model.Resume;
import com.lowagie.text.*;
import com.lowagie.text.Document;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.draw.VerticalPositionMark;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.math.BigInteger;
import java.util.List;
import java.util.Set;

import static com.atsresume.service.ResumeTextRenderer.*;
import static com.atsresume.service.TextUtil.isBlank;

@Service
public class ExportService {

    private static final Color DARK = new Color(33, 33, 33);
    private static final Set<String> SERIF = Set.of("times new roman", "georgia", "garamond", "cambria", "book antiqua");
    private static final java.util.Map<String, String> HEADINGS = java.util.Map.of(
            "summary", "PROFESSIONAL SUMMARY", "skills", "SKILLS", "experience", "PROFESSIONAL EXPERIENCE",
            "projects", "PROJECTS", "education", "EDUCATION", "certifications", "CERTIFICATIONS", "awards", "AWARDS");

    private static String heading(Resume r, String s) {
        Resume.CustomSection c = r.customSection(s);
        return c != null ? c.getTitle().trim().toUpperCase() : HEADINGS.get(s);
    }

    private static List<Resume.Award> items(Resume r, String s) {
        Resume.CustomSection c = r.customSection(s);
        return "awards".equals(s) ? r.getAwards() : c != null ? c.getItems() : List.of();
    }

    private record Fonts(Font name, Font title, Font small, Font heading, Font bold, Font body, Font italic) {}

    private static final Logger log = LoggerFactory.getLogger(ExportService.class);
    private static final Map<String, byte[]> CARLITO = new ConcurrentHashMap<>();

    private static BaseFont carlito(String file) throws DocumentException, IOException {
        byte[] data = CARLITO.computeIfAbsent(file, f -> {
            try (InputStream in = ExportService.class.getResourceAsStream("/fonts/" + f)) {
                return in.readAllBytes();
            } catch (IOException | NullPointerException e) {
                throw new IllegalStateException("Missing font " + f, e);
            }
        });
        return BaseFont.createFont(file, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, data, null);
    }

    private Fonts fonts(Resume.Layout l) {
        String family = l.getFontFamily() == null ? "" : l.getFontFamily().trim().toLowerCase();
        float fs = (float) l.getFontSize();
        if (family.isEmpty() || family.equals("calibri")) {
            try {
                BaseFont reg = carlito("Carlito-Regular.ttf"), bold = carlito("Carlito-Bold.ttf"), ital = carlito("Carlito-Italic.ttf");
                return new Fonts(new Font(bold, fs * 1.75f, Font.NORMAL, DARK), new Font(reg, fs * 1.1f, Font.NORMAL, DARK),
                        new Font(reg, fs * 0.92f, Font.NORMAL, DARK), new Font(bold, fs * 1.1f, Font.NORMAL, DARK),
                        new Font(bold, fs, Font.NORMAL, DARK), new Font(reg, fs, Font.NORMAL, DARK),
                        new Font(ital, fs * 0.95f, Font.NORMAL, DARK));
            } catch (Exception e) {
                log.warn("Carlito unavailable, falling back to Helvetica: {}", e.getMessage());
            }
        }
        boolean serif = SERIF.contains(family);
        String reg = serif ? FontFactory.TIMES_ROMAN : FontFactory.HELVETICA;
        String bold = serif ? FontFactory.TIMES_BOLD : FontFactory.HELVETICA_BOLD;
        String ital = serif ? FontFactory.TIMES_ITALIC : FontFactory.HELVETICA_OBLIQUE;
        return new Fonts(FontFactory.getFont(bold, fs * 1.75f, DARK), FontFactory.getFont(reg, fs * 1.1f, DARK),
                FontFactory.getFont(reg, fs * 0.92f, DARK), FontFactory.getFont(bold, fs * 1.1f, DARK),
                FontFactory.getFont(bold, fs, DARK), FontFactory.getFont(reg, fs, DARK), FontFactory.getFont(ital, fs * 0.95f, DARK));
    }

    private static boolean hasContent(Resume r, String section) {
        return switch (section) {
            case "summary" -> !isBlank(r.getSummary());
            case "skills" -> !skillLines(r).isEmpty();
            case "experience" -> r.getExperience().stream().anyMatch(e -> !isBlank(e.getRole()) || !isBlank(e.getCompany()));
            case "projects" -> r.getProjects().stream().anyMatch(p -> !isBlank(p.getName()));
            case "education" -> r.getEducation().stream().anyMatch(e -> !isBlank(e.getDegree()) || !isBlank(e.getInstitution()));
            case "certifications" -> r.getCertifications().stream().anyMatch(c -> !isBlank(c));
            default -> !isBlank(heading(r, section)) && hasItems(items(r, section));
        };
    }

    public byte[] toPdf(Resume r) {
        Resume.Layout l = r.getLayout();
        Fonts f = fonts(l);
        float m = (float) (l.getMargin() * 72);
        float lead = (float) l.getLineHeight();
        float para = (float) l.getParagraphSpacing();
        int bodyAlign = "justify".equals(l.getBodyAlign()) ? Element.ALIGN_JUSTIFIED : Element.ALIGN_LEFT;
        int headAlign = "left".equals(l.getHeaderAlign()) ? Element.ALIGN_LEFT : Element.ALIGN_CENTER;

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, m, m, m, m);
        PdfWriter writer = PdfWriter.getInstance(doc, out);
        doc.addTitle(isBlank(r.getFullName()) ? "Resume" : r.getFullName() + " - Resume");
        doc.addAuthor(r.getFullName());
        doc.open();

        add(doc, r.getFullName(), f.name(), headAlign, lead, 0, 1);
        add(doc, r.getTitle(), f.title(), headAlign, lead, 0, 1);
        add(doc, contactLine(r), f.small(), headAlign, lead, 0, 0);

        for (String s : r.orderedSections()) {
            if (!hasContent(r, s)) continue;
            float hs = f.heading().getSize();
            float after = hs * 0.25f + para + 3;
            Paragraph h = new Paragraph(heading(r, s), f.heading());
            h.setLeading(hs * 1.2f);
            h.setSpacingBefore((float) l.getSectionSpacing());
            h.setSpacingAfter(after);
            doc.add(h);
            float ruleY = writer.getVerticalPosition(false) + after - hs * 0.22f;
            PdfContentByte cb = writer.getDirectContent();
            cb.saveState();
            cb.setColorStroke(DARK);
            cb.setLineWidth(0.75f);
            cb.moveTo(doc.left(), ruleY);
            cb.lineTo(doc.right(), ruleY);
            cb.stroke();
            cb.restoreState();
            switch (s) {
                case "summary" -> add(doc, r.getSummary(), f.body(), bodyAlign, lead, 0, para);
                case "skills" -> {
                    List<String[]> lines = skillLines(r);
                    boolean stacked = "stacked".equals(l.getSkillsStyle());
                    for (int i = 0; i < lines.size(); i++) {
                        String cat = lines.get(i)[0], items = lines.get(i)[1];
                        float above = i == 0 ? 0 : (float) l.getSkillSpaceAbove();
                        float below = (float) l.getSkillSpaceBelow();
                        if (stacked && !cat.isEmpty()) {
                            add(doc, cat, f.bold(), Element.ALIGN_LEFT, lead, above, below);
                            add(doc, items, f.body(), bodyAlign, lead, 0, 0);
                        } else {
                            Paragraph p = new Paragraph();
                            if (!cat.isEmpty()) p.add(new Chunk(cat + ": ", f.bold()));
                            p.add(new Chunk(items, f.body()));
                            p.setLeading(f.body().getSize() * lead);
                            p.setAlignment(bodyAlign);
                            p.setSpacingBefore(above);
                            p.setSpacingAfter(below);
                            doc.add(p);
                        }
                    }
                }
                case "experience" -> {
                    for (Resume.Experience e : r.getExperience()) {
                        if (isBlank(e.getRole()) && isBlank(e.getCompany())) continue;
                        split(doc, join(", ", e.getRole(), e.getCompany()), f.bold(), dates(e.getStartDate(), e.getEndDate()), f.bold(), lead, para);
                        if (!isBlank(e.getLocation())) add(doc, e.getLocation(), f.italic(), Element.ALIGN_LEFT, lead, 0, 0);
                        bullets(doc, e.getBullets(), f.body(), bodyAlign, lead, para);
                    }
                }
                case "projects" -> {
                    for (Resume.Project p : r.getProjects()) {
                        if (isBlank(p.getName())) continue;
                        split(doc, p.getName(), f.bold(), p.getDate(), f.bold(), lead, para);
                        add(doc, p.getDescription(), f.body(), bodyAlign, lead, 0, para / 2);
                    }
                }
                case "education" -> {
                    for (Resume.Education e : r.getEducation()) {
                        if (isBlank(e.getDegree()) && isBlank(e.getInstitution())) continue;
                        split(doc, join(", ", e.getDegree(), e.getInstitution()), f.bold(), dates(e.getStartDate(), e.getEndDate()), f.bold(), lead, para);
                        add(doc, join(" | ", e.getLocation(), e.getGrade()), f.italic(), Element.ALIGN_LEFT, lead, 0, 0);
                    }
                }
                case "certifications" -> bullets(doc, r.getCertifications(), f.body(), bodyAlign, lead, 0);
                default -> {
                    for (Resume.Award a : items(r, s)) {
                        if (isBlank(a.getTitle()) && isBlank(a.getDescription())) continue;
                        split(doc, join(", ", a.getTitle(), a.getOrganization()), f.bold(), a.getDate(), f.bold(), lead, para);
                        add(doc, a.getDescription(), f.body(), bodyAlign, lead, 0, para / 2);
                    }
                }
            }
        }
        doc.close();
        return out.toByteArray();
    }

    private void add(Document doc, String text, Font font, int align, float lead, float before, float after) {
        if (isBlank(text)) return;
        Paragraph p = new Paragraph(text.trim().replaceAll("\\s+", " "), font);
        p.setLeading(font.getSize() * lead);
        p.setAlignment(align);
        p.setSpacingBefore(before);
        p.setSpacingAfter(after);
        doc.add(p);
    }

    private void split(Document doc, String left, Font lf, String right, Font rf, float lead, float before) {
        Paragraph p = new Paragraph();
        p.setLeading(lf.getSize() * lead);
        p.setSpacingBefore(before + 2);
        p.setIndentationRight(-3f);
        p.add(new Chunk(isBlank(left) ? " " : left.trim(), lf));
        String r = isBlank(right) ? "" : right.trim();
        if (!r.isEmpty()) {
            float rw = rf.getCalculatedBaseFont(false).getWidthPoint(r, rf.getCalculatedSize());
            Chunk tab = new Chunk(new VerticalPositionMark(), doc.right() - doc.left() - rw, true);
            tab.setFont(FontFactory.getFont(FontFactory.HELVETICA, 0.01f));
            p.add(tab);
            p.add(new Chunk(r, rf));
        }
        doc.add(p);
    }

    private void bullets(Document doc, List<String> items, Font font, int align, float lead, float para) {
        List<String> clean = clean(items);
        if (clean.isEmpty()) return;
        com.lowagie.text.List list = new com.lowagie.text.List(false, font.getSize() * 1.1f);
        list.setListSymbol(new Chunk("\u2022", font));
        list.setIndentationLeft(4);
        for (String s : clean) {
            ListItem li = new ListItem(s, font);
            li.setLeading(font.getSize() * lead);
            li.setAlignment(align);
            li.setSpacingAfter(para / 2);
            list.add(li);
        }
        doc.add(list);
    }

    public byte[] toDocx(Resume r) {
        Resume.Layout l = r.getLayout();
        Docx d = new Docx(l);
        try (XWPFDocument doc = d.doc; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ParagraphAlignment head = "left".equals(l.getHeaderAlign()) ? ParagraphAlignment.LEFT : ParagraphAlignment.CENTER;
            d.text(d.para(head, 0, 1), r.getFullName(), 1.75, true, false);
            d.text(d.para(head, 0, 1), r.getTitle(), 1.1, false, false);
            d.text(d.para(head, 0, 0), contactLine(r), 0.92, false, false);

            for (String s : r.orderedSections()) {
                if (!hasContent(r, s)) continue;
                XWPFParagraph h = d.para(ParagraphAlignment.LEFT, l.getSectionSpacing(), l.getParagraphSpacing() + 3);
                h.setBorderBottom(Borders.SINGLE);
                d.text(h, heading(r, s), 1.1, true, false);
                switch (s) {
                    case "summary" -> d.text(d.body(0, l.getParagraphSpacing()), r.getSummary(), 1, false, false);
                    case "skills" -> {
                        List<String[]> lines = skillLines(r);
                        boolean stacked = "stacked".equals(l.getSkillsStyle());
                        for (int i = 0; i < lines.size(); i++) {
                            String cat = lines.get(i)[0], items = lines.get(i)[1];
                            double above = i == 0 ? 0 : l.getSkillSpaceAbove();
                            if (stacked && !cat.isEmpty()) {
                                d.text(d.para(ParagraphAlignment.LEFT, above, l.getSkillSpaceBelow()), cat, 1, true, false);
                                d.text(d.body(0, 0), items, 1, false, false);
                            } else {
                                XWPFParagraph p = d.body(above, l.getSkillSpaceBelow());
                                if (!cat.isEmpty()) d.text(p, cat + ": ", 1, true, false);
                                d.text(p, items, 1, false, false);
                            }
                        }
                    }
                    case "experience" -> {
                        for (Resume.Experience e : r.getExperience()) {
                            if (isBlank(e.getRole()) && isBlank(e.getCompany())) continue;
                            XWPFParagraph p = d.para(ParagraphAlignment.LEFT, l.getParagraphSpacing() + 2, 0);
                            d.text(p, join(", ", e.getRole(), e.getCompany()), 1, true, false);
                            String dt = dates(e.getStartDate(), e.getEndDate());
                            if (!dt.isEmpty()) d.text(p, "  |  " + dt, 1, true, false);
                            if (!isBlank(e.getLocation())) d.text(d.para(ParagraphAlignment.LEFT, 0, 0), e.getLocation(), 0.95, false, true);
                            d.bullets(e.getBullets());
                        }
                    }
                    case "projects" -> {
                        for (Resume.Project p : r.getProjects()) {
                            if (isBlank(p.getName())) continue;
                            d.entry(p.getName(), p.getDate(), p.getDescription());
                        }
                    }
                    case "education" -> {
                        for (Resume.Education e : r.getEducation()) {
                            if (isBlank(e.getDegree()) && isBlank(e.getInstitution())) continue;
                            XWPFParagraph p = d.para(ParagraphAlignment.LEFT, l.getParagraphSpacing() + 2, 0);
                            d.text(p, join(", ", e.getDegree(), e.getInstitution()), 1, true, false);
                            String dt = dates(e.getStartDate(), e.getEndDate());
                            if (!dt.isEmpty()) d.text(p, "  |  " + dt, 1, true, false);
                            String sub = join(" | ", e.getLocation(), e.getGrade());
                            if (!sub.isEmpty()) d.text(d.para(ParagraphAlignment.LEFT, 0, 0), sub, 0.95, false, true);
                        }
                    }
                    case "certifications" -> d.bullets(r.getCertifications());
                    default -> {
                        for (Resume.Award a : items(r, s)) {
                            if (isBlank(a.getTitle()) && isBlank(a.getDescription())) continue;
                            d.entry(join(", ", a.getTitle(), a.getOrganization()), a.getDate(), a.getDescription());
                        }
                    }
                }
            }
            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class Docx {
        final XWPFDocument doc = new XWPFDocument();
        final Resume.Layout l;

        Docx(Resume.Layout l) {
            this.l = l;
            CTSectPr sect = doc.getDocument().getBody().addNewSectPr();
            CTPageSz sz = sect.addNewPgSz();
            sz.setW(BigInteger.valueOf(12240));
            sz.setH(BigInteger.valueOf(15840));
            CTPageMar mar = sect.addNewPgMar();
            BigInteger tw = BigInteger.valueOf(Math.round(l.getMargin() * 1440));
            mar.setTop(tw);
            mar.setBottom(tw);
            mar.setLeft(tw);
            mar.setRight(tw);
        }

        XWPFParagraph para(ParagraphAlignment align, double beforePt, double afterPt) {
            XWPFParagraph p = doc.createParagraph();
            p.setAlignment(align);
            p.setSpacingBefore((int) Math.round(beforePt * 20));
            p.setSpacingAfter((int) Math.round(afterPt * 20));
            p.setSpacingBetween(l.getLineHeight(), LineSpacingRule.AUTO);
            return p;
        }

        XWPFParagraph body(double beforePt, double afterPt) {
            return para("justify".equals(l.getBodyAlign()) ? ParagraphAlignment.BOTH : ParagraphAlignment.LEFT, beforePt, afterPt);
        }

        void text(XWPFParagraph p, String text, double scale, boolean bold, boolean italic) {
            if (isBlank(text)) return;
            XWPFRun r = p.createRun();
            r.setFontFamily(isBlank(l.getFontFamily()) ? "Calibri" : l.getFontFamily());
            r.setFontSize(Math.round(l.getFontSize() * scale * 2) / 2.0);
            r.setBold(bold);
            r.setItalic(italic);
            r.setText(text.replaceAll("\\s+", " ").replaceFirst("^\\s+", ""));
        }

        void entry(String title, String date, String description) {
            XWPFParagraph p = para(ParagraphAlignment.LEFT, l.getParagraphSpacing() + 2, 0);
            text(p, title, 1, true, false);
            if (!isBlank(date)) text(p, "  |  " + date.trim(), 1, true, false);
            if (!isBlank(description)) text(body(0, l.getParagraphSpacing() / 2), description, 1, false, false);
        }

        void bullets(List<String> items) {
            for (String s : clean(items)) {
                XWPFParagraph p = body(0, l.getParagraphSpacing() / 2);
                p.setIndentationLeft(360);
                p.setIndentationHanging(220);
                text(p, "\u2022  " + s, 1, false, false);
            }
        }
    }
}
