package com.mailanalyzer.service;

import java.util.List;

public record AnalysisResult(RiskLevel riskLevel, List<String> reasons, List<ThreatType> threatTypes, Source source) {

    /** Sonucu kimin ürettiği. Kullanıcı, yapay zeka yanıt vermediğinde bunu görür. */
    public enum Source {
        AI, RULES
    }
}
