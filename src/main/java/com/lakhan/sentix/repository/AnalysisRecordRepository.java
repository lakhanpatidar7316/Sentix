package com.lakhan.sentix.repository;

import com.lakhan.sentix.entity.AnalysisRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AnalysisRecordRepository extends JpaRepository<AnalysisRecord, Long> {
    List<AnalysisRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<AnalysisRecord> findByUserIdAndSentimentLabelOrderByCreatedAtDesc(Long userId, String sentimentLabel);
    Optional<AnalysisRecord> findByIdAndUserId(Long id, Long userId);
}