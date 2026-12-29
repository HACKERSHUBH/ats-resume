package com.atsresume.web;

import com.atsresume.model.Dtos.*;
import com.atsresume.model.Resume;
import com.atsresume.service.*;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final AtsScoringService scoring;
    private final TailorService tailor;
    private final ResumeParserService parser;
    private final ExportService export;
    private final AiRewriter ai;
    private final ProofreadService proofreader;

    public ApiController(AtsScoringService scoring, TailorService tailor, ResumeParserService parser,
                         ExportService export, AiRewriter ai, ProofreadService proofreader) {
        this.proofreader = proofreader;
        this.scoring = scoring;
        this.tailor = tailor;
        this.parser = parser;
        this.export = export;
        this.ai = ai;
    }

    @GetMapping("/info")
    public Map<String, Object> info() {
        String commit = System.getenv().getOrDefault("RENDER_GIT_COMMIT", "local");
        return Map.of("aiEnabled", ai.enabled(), "version", "1.0.0", "commit", commit.substring(0, Math.min(7, commit.length())));
    }

    @PostMapping("/ats/score")
    public AtsReport score(@RequestBody ScoreRequest req) {
        if (req.resume() != null) return scoring.score(req.resume(), req.jobDescription());
        if (TextUtil.isBlank(req.resumeText())) throw new ResponseStatusException(BAD_REQUEST, "Resume text is required");
        return scoring.score(req.resumeText(), req.jobDescription());
    }

    @PostMapping(value = "/ats/score-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AtsReport scoreFile(@RequestPart("file") MultipartFile file,
                               @RequestPart(value = "jobDescription", required = false) String jd) {
        return scoring.score(parser.extractText(file), jd);
    }

    @PostMapping("/ats/tailor")
    public TailorResponse tailor(@RequestBody TailorRequest req) {
        return tailor.tailor(req);
    }

    @PostMapping(value = "/resume/parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ParseResponse parse(@RequestPart("file") MultipartFile file) {
        ResumeParserService.Extracted ex = parser.extract(file);
        return new ParseResponse(ex.text(), parser.parse(ex));
    }

    @PostMapping("/resume/proofread")
    public List<ProofreadService.Correction> proofread(@RequestBody Resume resume) {
        return proofreader.check(resume);
    }

    @PostMapping("/resume/parse-text")
    public ParseResponse parseText(@RequestBody Map<String, String> body) {
        String text = body.getOrDefault("text", "");
        return new ParseResponse(text, parser.parse(text));
    }

    @PostMapping("/resume/export/pdf")
    public ResponseEntity<byte[]> pdf(@RequestBody Resume resume) {
        return file(export.toPdf(resume), fileName(resume, "pdf"), MediaType.APPLICATION_PDF);
    }

    @PostMapping("/resume/export/docx")
    public ResponseEntity<byte[]> docx(@RequestBody Resume resume) {
        return file(export.toDocx(resume), fileName(resume, "docx"),
                MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
    }

    private ResponseEntity<byte[]> file(byte[] data, String name, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(type).body(data);
    }

    private String fileName(Resume r, String ext) {
        String base = TextUtil.isBlank(r.getFullName()) ? "Resume" : r.getFullName().trim().replaceAll("[^A-Za-z0-9]+", "_") + "_Resume";
        return base + "." + ext;
    }
}
