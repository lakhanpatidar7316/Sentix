package com.lakhan.sentix.service;

import com.lakhan.sentix.entity.AnalysisRecord;
import com.lakhan.sentix.entity.User;
import com.lakhan.sentix.repository.AnalysisRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class SentimentService {

    private final AnalysisRecordRepository analysisRepository;
    private final LexiconStorageService lexicon;

    private static final Set<String> NEGATION_WORDS = Set.of(
            "not", "no", "never", "hardly", "barely", "dont", "don't",
            "didnt", "didn't", "wasnt", "wasn't", "werent", "weren't",
            "isnt", "isn't", "cant", "can't", "wont", "won't", "neither", "nor",
            // Hinglish negations
            "nahi", "nahin", "nhi", "na", "naa", "mat", "bilkulnahi"
    );

    private static final Set<String> INTENSIFIERS = Set.of(
            "very", "really", "extremely", "super", "so", "too", "highly", "totally", "absolutely",
            // Hinglish intensifiers
            "bahut", "bohot", "bhot", "bahot", "ekdum", "ekdam", "zyada", "jyada", "kaafi", "kafi", "bilkul", "pura", "poora"
    );

    public SentimentService(AnalysisRecordRepository analysisRepository,
                            LexiconStorageService lexicon) {
        this.analysisRepository = analysisRepository;
        this.lexicon = lexicon;
    }

    public AnalysisRecord analyzeText(User user, String title, String text) {
        String cleanTitle = (title == null || title.isBlank()) ? "Text Analysis" : title.trim();
        List<String> lines = Arrays.stream(text.split("\\r?\\n+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Please enter some text to analyze.");
        }

        AnalysisRecord record = evaluateLines(lines);
        record.setUser(user);
        record.setTitle(truncate(cleanTitle, 120));
        record.setSourceType("TEXT");
        record.setPreviewText(truncate(text.trim(), 300));
        return analysisRepository.save(record);
    }

    public AnalysisRecord analyzeFile(User user, String title, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty.");
        }

        String originalName = Optional.ofNullable(file.getOriginalFilename()).orElse("feedback.txt");
        String lowerName = originalName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".txt") && !lowerName.endsWith(".csv")) {
            throw new IllegalArgumentException("Only .txt and .csv files are supported.");
        }

        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;

                if (firstLine && lowerName.endsWith(".csv")
                        && trimmed.toLowerCase(Locale.ROOT).matches("^(id,)?(feedback|review|comment|text|message).*")) {
                    firstLine = false;
                    continue;
                }
                firstLine = false;
                lines.add(trimmed);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read the uploaded file.");
        }

        if (lines.isEmpty()) {
            throw new IllegalArgumentException("No readable text entries found in the file.");
        }

        String cleanTitle = (title == null || title.isBlank()) ? "File: " + originalName : title.trim();
        AnalysisRecord record = evaluateLines(lines);
        record.setUser(user);
        record.setTitle(truncate(cleanTitle, 120));
        record.setSourceType("FILE");
        record.setFileName(truncate(originalName, 120));
        record.setPreviewText(truncate(String.join(" | ", lines), 300));
        return analysisRepository.save(record);
    }

    private AnalysisRecord evaluateLines(List<String> lines) {
        Set<String> posSet = lexicon.getPositiveWords();
        Set<String> negSet = lexicon.getNegativeWords();
        Set<String> stopSet = lexicon.getStopWords();

        TreeMap<String, Integer> keywordCounts = new TreeMap<>();
        int totalMeaningfulWords = 0;
        int positiveHits = 0;
        int negativeHits = 0;
        double rawScoreSum = 0.0;
        double maxPossibleSum = 0.0;

        for (String line : lines) {
            String[] rawTokens = line.toLowerCase(Locale.ROOT).trim().split("\\s+");
            List<String> tokens = new ArrayList<>();

            for (String raw : rawTokens) {
                String cleaned = stripOuterSymbols(raw);
                if (cleaned.isEmpty() || lexicon.getSpecialSymbols().contains(cleaned)) continue;

                boolean keep = NEGATION_WORDS.contains(cleaned)
                        || INTENSIFIERS.contains(cleaned)
                        || posSet.contains(cleaned)
                        || negSet.contains(cleaned);

                if (stopSet.contains(cleaned) && !keep) continue;
                tokens.add(cleaned);
            }

            for (int i = 0; i < tokens.size(); i++) {
                String word = tokens.get(i);
                totalMeaningfulWords++;

                boolean negatedBefore = (i > 0 && NEGATION_WORDS.contains(tokens.get(i - 1)));
                boolean negatedAfter = (i + 1 < tokens.size()
                        && Set.of("nahi", "nahin", "nhi", "na", "naa").contains(tokens.get(i + 1)));
                boolean negated = negatedBefore || negatedAfter;
                double weight = (i > 0 && INTENSIFIERS.contains(tokens.get(i - 1))) ? 1.5 : 1.0;

                if (posSet.contains(word)) {
                    if (negated) {
                        negativeHits++;
                        rawScoreSum -= weight;
                        keywordCounts.merge("not " + word, 1, Integer::sum);
                    } else {
                        positiveHits++;
                        rawScoreSum += weight;
                        keywordCounts.merge(word, 1, Integer::sum);
                    }
                    maxPossibleSum += weight;
                } else if (negSet.contains(word)) {
                    if (negated) {
                        positiveHits++;
                        rawScoreSum += weight;
                        keywordCounts.merge("not " + word, 1, Integer::sum);
                    } else {
                        negativeHits++;
                        rawScoreSum -= weight;
                        keywordCounts.merge(word, 1, Integer::sum);
                    }
                    maxPossibleSum += weight;
                }
            }
        }

        double score = maxPossibleSum == 0 ? 0.0 : round((rawScoreSum / maxPossibleSum) * 100.0);
        double denom = Math.max(1, totalMeaningfulWords);

        double posPct = round((positiveHits * 100.0) / denom);
        double negPct = round((negativeHits * 100.0) / denom);
        double neuPct = round(Math.max(0.0, 100.0 - posPct - negPct));

        String label = score >= 15.0 ? "POSITIVE" : (score <= -15.0 ? "NEGATIVE" : "NEUTRAL");

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(keywordCounts.entrySet());
        sorted.sort(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                .reversed()
                .thenComparing(Map.Entry::getKey));

        StringBuilder keywordsBuilder = new StringBuilder();
        int limit = Math.min(10, sorted.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) keywordsBuilder.append(",");
            keywordsBuilder.append(sorted.get(i).getKey()).append(":").append(sorted.get(i).getValue());
        }

        AnalysisRecord record = new AnalysisRecord();
        record.setSentimentLabel(label);
        record.setScore(score);
        record.setPositivePercent(posPct);
        record.setNegativePercent(negPct);
        record.setNeutralPercent(neuPct);
        record.setTotalEntries(lines.size());
        record.setTotalWords(totalMeaningfulWords);
        record.setPositiveCount(positiveHits);
        record.setNegativeCount(negativeHits);
        record.setTopKeywords(truncate(keywordsBuilder.toString(), 1000));
        return record;
    }

    private String stripOuterSymbols(String raw) {
        Set<String> symbols = lexicon.getSpecialSymbols();
        int start = 0;
        int end = raw.length();
        while (start < end && symbols.contains(String.valueOf(raw.charAt(start)))) start++;
        while (end > start && symbols.contains(String.valueOf(raw.charAt(end - 1)))
                && raw.charAt(end - 1) != '+') end--;
        return raw.substring(start, end);
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return "";
        return value.length() <= maxLen ? value : value.substring(0, maxLen - 3) + "...";
    }
}