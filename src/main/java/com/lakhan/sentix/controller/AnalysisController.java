package com.lakhan.sentix.controller;

import com.lakhan.sentix.dto.TextAnalysisRequest;
import com.lakhan.sentix.entity.AnalysisRecord;
import com.lakhan.sentix.entity.User;
import com.lakhan.sentix.repository.AnalysisRecordRepository;
import com.lakhan.sentix.service.LexiconStorageService;
import com.lakhan.sentix.service.SentimentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final SentimentService sentimentService;
    private final LexiconStorageService lexiconService;
    private final AnalysisRecordRepository analysisRepository;

    public AnalysisController(SentimentService sentimentService,
                              LexiconStorageService lexiconService,
                              AnalysisRecordRepository analysisRepository) {
        this.sentimentService = sentimentService;
        this.lexiconService = lexiconService;
        this.analysisRepository = analysisRepository;
    }

    @PostMapping("/text")
    public ResponseEntity<?> analyzeText(@AuthenticationPrincipal User user,
                                         @Valid @RequestBody TextAnalysisRequest req) {
        AnalysisRecord saved = sentimentService.analyzeText(user, req.title(), req.text());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(saved));
    }

    @PostMapping("/file")
    public ResponseEntity<?> analyzeFile(@AuthenticationPrincipal User user,
                                         @RequestParam(value = "title", required = false) String title,
                                         @RequestParam("file") MultipartFile file) {
        AnalysisRecord saved = sentimentService.analyzeFile(user, title, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(saved));
    }

    @GetMapping("/history")
    public List<Map<String, Object>> history(
            @AuthenticationPrincipal User user,
            @RequestParam(value = "sentiment", required = false) String sentiment) {
        List<AnalysisRecord> records;
        if (sentiment != null && !sentiment.isBlank() && !sentiment.equalsIgnoreCase("ALL")) {
            records = analysisRepository.findByUserIdAndSentimentLabelOrderByCreatedAtDesc(
                    user.getId(), sentiment.trim().toUpperCase(Locale.ROOT));
        } else {
            records = analysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        }
        return records.stream().map(this::toResponse).toList();
    }

    @GetMapping("/stats")
    public Map<String, Object> stats(@AuthenticationPrincipal User user) {
        List<AnalysisRecord> all = analysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        long positive = all.stream().filter(r -> "POSITIVE".equals(r.getSentimentLabel())).count();
        long negative = all.stream().filter(r -> "NEGATIVE".equals(r.getSentimentLabel())).count();
        long neutral = all.stream().filter(r -> "NEUTRAL".equals(r.getSentimentLabel())).count();
        double avgScore = all.isEmpty() ? 0.0
                : Math.round(all.stream().mapToDouble(AnalysisRecord::getScore).average().orElse(0.0) * 10.0) / 10.0;

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", all.size());
        map.put("positive", positive);
        map.put("negative", negative);
        map.put("neutral", neutral);
        map.put("averageScore", avgScore);
        map.put("lexiconPositiveCount", lexiconService.getPositiveWords().size());
        map.put("lexiconNegativeCount", lexiconService.getNegativeWords().size());
        return map;
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(@AuthenticationPrincipal User user) {
        List<AnalysisRecord> records = analysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        StringBuilder csv = new StringBuilder();
        csv.append("ID,Title,Source,Sentiment,Score,Positive%,Negative%,Neutral%,Entries,Words,Keywords,CreatedAt\n");
        for (AnalysisRecord r : records) {
            csv.append(r.getId()).append(",")
                    .append(csvCell(r.getTitle())).append(",")
                    .append(r.getSourceType()).append(",")
                    .append(r.getSentimentLabel()).append(",")
                    .append(r.getScore()).append(",")
                    .append(r.getPositivePercent()).append(",")
                    .append(r.getNegativePercent()).append(",")
                    .append(r.getNeutralPercent()).append(",")
                    .append(r.getTotalEntries()).append(",")
                    .append(r.getTotalWords()).append(",")
                    .append(csvCell(r.getTopKeywords())).append(",")
                    .append(r.getCreatedAt()).append("\n");
        }

        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"sentix-history.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(bytes);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        Optional<AnalysisRecord> recordOpt = analysisRepository.findByIdAndUserId(id, user.getId());
        if (recordOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Record not found."));
        }
        analysisRepository.delete(recordOpt.get());
        return ResponseEntity.ok(Map.of("message", "Deleted successfully."));
    }

    // Dynamic file-based lexicon update (also ready for future AI integration!)
    @PostMapping("/lexicon")
    public ResponseEntity<?> addLexiconWord(@RequestBody Map<String, String> body) {
        String type = body.getOrDefault("type", "");
        String word = body.getOrDefault("word", "");
        boolean added = lexiconService.addWord(type, word);
        if (!added) {
            return ResponseEntity.ok(Map.of(
                    "added", false,
                    "message", "Word already exists in " + type.toUpperCase(Locale.ROOT) + " list."
            ));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "added", true,
                "message", "Added '" + word.trim().toLowerCase(Locale.ROOT) + "' to " + type.toUpperCase(Locale.ROOT) + " file!",
                "lexiconPositiveCount", lexiconService.getPositiveWords().size(),
                "lexiconNegativeCount", lexiconService.getNegativeWords().size()
        ));
    }

    private Map<String, Object> toResponse(AnalysisRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("title", r.getTitle());
        m.put("sourceType", r.getSourceType());
        m.put("fileName", r.getFileName() == null ? "" : r.getFileName());
        m.put("previewText", r.getPreviewText());
        m.put("sentimentLabel", r.getSentimentLabel());
        m.put("score", r.getScore());
        m.put("positivePercent", r.getPositivePercent());
        m.put("negativePercent", r.getNegativePercent());
        m.put("neutralPercent", r.getNeutralPercent());
        m.put("totalEntries", r.getTotalEntries());
        m.put("totalWords", r.getTotalWords());
        m.put("positiveCount", r.getPositiveCount());
        m.put("negativeCount", r.getNegativeCount());
        m.put("topKeywords", r.getTopKeywords());
        m.put("createdAt", r.getCreatedAt().toString());
        return m;
    }

    private String csvCell(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}