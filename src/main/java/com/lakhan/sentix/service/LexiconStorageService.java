package com.lakhan.sentix.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LexiconStorageService {

    private static final String POS_FILE = "PositiveSentimantWordList.txt";
    private static final String NEG_FILE = "negativeSantimentWordList.txt";
    private static final String STOP_FILE = "StopWord.txt";
    private static final String SYMBOL_FILE = "SpecialSymbol.txt";

    private final Path lexiconDir;

    // Thread-safe sets so new words can be added live without restart
    private final Set<String> positiveWords = ConcurrentHashMap.newKeySet();
    private final Set<String> negativeWords = ConcurrentHashMap.newKeySet();
    private final Set<String> stopWords = ConcurrentHashMap.newKeySet();
    private final Set<String> specialSymbols = ConcurrentHashMap.newKeySet();

    public LexiconStorageService(@Value("${app.lexicon.dir:lexicon-data}") String dir) {
        this.lexiconDir = Paths.get(dir);
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(lexiconDir);
            copySeedIfMissing(POS_FILE);
            copySeedIfMissing(NEG_FILE);
            copySeedIfMissing(STOP_FILE);
            copySeedIfMissing(SYMBOL_FILE);
            reloadAll();
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize lexicon folder: " + lexiconDir, e);
        }
    }

    private void copySeedIfMissing(String fileName) throws IOException {
        Path target = lexiconDir.resolve(fileName);
        if (Files.notExists(target)) {
            ClassPathResource resource = new ClassPathResource("lexicon/" + fileName);
            try (InputStream in = resource.getInputStream()) {
                Files.copy(in, target);
            }
        }
    }

    public synchronized void reloadAll() throws IOException {
        positiveWords.clear();
        negativeWords.clear();
        stopWords.clear();
        specialSymbols.clear();

        readLinesInto(lexiconDir.resolve(POS_FILE), positiveWords);
        readLinesInto(lexiconDir.resolve(NEG_FILE), negativeWords);
        readTokensInto(lexiconDir.resolve(STOP_FILE), stopWords);
        readTokensInto(lexiconDir.resolve(SYMBOL_FILE), specialSymbols);

        System.out.println("Sentix Lexicon Folder Ready (" + lexiconDir.toAbsolutePath() + ")");
        System.out.println("Loaded -> Positive: " + positiveWords.size()
                + ", Negative: " + negativeWords.size()
                + ", StopWords: " + stopWords.size()
                + ", Symbols: " + specialSymbols.size());
    }

    // Call this from an Admin API or future AI service to append new words dynamically!
    public synchronized boolean addWord(String type, String rawWord) {
        if (rawWord == null || rawWord.isBlank()) {
            throw new IllegalArgumentException("Word cannot be empty.");
        }
        String word = rawWord.trim().toLowerCase(Locale.ROOT);
        String fileName;
        Set<String> targetSet;
        boolean spaceSeparated = false;

        switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "POSITIVE" -> { fileName = POS_FILE; targetSet = positiveWords; }
            case "NEGATIVE" -> { fileName = NEG_FILE; targetSet = negativeWords; }
            case "STOP" -> { fileName = STOP_FILE; targetSet = stopWords; spaceSeparated = true; }
            default -> throw new IllegalArgumentException("Type must be POSITIVE, NEGATIVE, or STOP.");
        }

        if (targetSet.contains(word)) {
            return false; // Already exists
        }

        Path file = lexiconDir.resolve(fileName);
        try (BufferedWriter writer = Files.newBufferedWriter(
                file, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            if (spaceSeparated) {
                writer.write(" " + word);
            } else {
                writer.newLine();
                writer.write(word);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to update lexicon file: " + fileName, e);
        }

        targetSet.add(word);
        return true;
    }

    private void readLinesInto(Path file, Set<String> target) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim().toLowerCase(Locale.ROOT);
                if (!word.isEmpty()) target.add(word);
            }
        }
    }

    private void readTokensInto(Path file, Set<String> target) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                for (String part : line.trim().split("\\s+")) {
                    String token = part.trim().toLowerCase(Locale.ROOT);
                    if (!token.isEmpty()) target.add(token);
                }
            }
        }
    }

    public Set<String> getPositiveWords() { return positiveWords; }
    public Set<String> getNegativeWords() { return negativeWords; }
    public Set<String> getStopWords() { return stopWords; }
    public Set<String> getSpecialSymbols() { return specialSymbols; }
}