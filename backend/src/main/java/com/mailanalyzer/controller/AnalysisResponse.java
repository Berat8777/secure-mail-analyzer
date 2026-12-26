package com.mailanalyzer.controller;

import com.mailanalyzer.service.AnalysisResult;

import java.util.List;

/** {@code source} "RULES" ise yapay zeka yanıt vermemiştir ve arayüz bunu kullanıcıya söyler. */
public record AnalysisResponse(String riskLevel, List<String> riskReasons, String source) {

    static AnalysisResponse of(AnalysisResult result) {
        return new AnalysisResponse(result.riskLevel().name(), result.reasons(), result.source().name());
    }
}
