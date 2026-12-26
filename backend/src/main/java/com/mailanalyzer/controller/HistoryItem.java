package com.mailanalyzer.controller;

import com.mailanalyzer.entity.Analysis;

import java.time.LocalDateTime;

public record HistoryItem(Integer id, String contentType, String content, String riskLevel, String source, LocalDateTime createdAt) {

    static HistoryItem of(Analysis analysis) {
        return new HistoryItem(analysis.getId(), analysis.getContentType(), analysis.getContent(),
                analysis.getRiskLevel(), analysis.getSource(), analysis.getCreatedAt());
    }
}
