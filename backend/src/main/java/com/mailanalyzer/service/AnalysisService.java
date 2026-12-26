package com.mailanalyzer.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mailanalyzer.entity.Analysis;
import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.AnalysisRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AnalysisService {

    private final AnalysisRepository analysisRepository;
    private final LlmService llmService;
    private final RuleEngine ruleEngine = new RuleEngine();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AnalysisService(AnalysisRepository analysisRepository, LlmService llmService) {
        this.analysisRepository = analysisRepository;
        this.llmService = llmService;
    }

    public AnalysisResult analyzeAndSave(User user, ContentType type, String content) {
        AnalysisResult result = analyze(type, content);

        Analysis analysis = new Analysis();
        analysis.setUser(user);
        analysis.setContentType(type.name());
        analysis.setContent(content);
        analysis.setRiskLevel(result.riskLevel().name());
        analysis.setRiskReasons(toJson(result.reasons()));
        analysis.setThreatTypes(toJson(result.threatTypes()));
        analysis.setSource(result.source().name());
        analysisRepository.save(analysis);
        return result;
    }

    AnalysisResult analyze(ContentType type, String content) {
        AnalysisResult rules = ruleEngine.analyze(content, type);
        try {
            return combine(llmService.analyze(content, type), rules);
        } catch (LlmService.LlmException e) {
            return rules;
        }
    }

    /**
     * Kurallar yüksek risk bulduysa yapay zeka bunu "düşük"e indiremez. İncelenen metin modeli
     * kandırmayı başarsa bile kullanıcı en az orta risk ve nedenini görür.
     */
    static AnalysisResult combine(AnalysisResult ai, AnalysisResult rules) {
        if (rules.riskLevel() != RiskLevel.HIGH || ai.riskLevel() != RiskLevel.LOW) {
            return ai;
        }
        List<String> reasons = new ArrayList<>(rules.reasons());
        reasons.add("Yapay zeka düşük risk dedi ama kurallar yukarıdaki işaretleri buldu.");
        Set<ThreatType> threats = new LinkedHashSet<>(rules.threatTypes());
        threats.addAll(ai.threatTypes());
        return new AnalysisResult(RiskLevel.MEDIUM, reasons, List.copyOf(threats), AnalysisResult.Source.AI);
    }

    public List<Analysis> getUserAnalyses(Integer userId) {
        return analysisRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public SystemStats getSystemStats() {
        Map<ThreatType, Integer> counts = new EnumMap<>(ThreatType.class);
        for (String json : analysisRepository.findAllThreatTypes()) {
            for (ThreatType type : fromJson(json)) {
                counts.merge(type, 1, Integer::sum);
            }
        }
        List<ThreatCount> commonThreats = counts.entrySet().stream()
                .sorted(Map.Entry.<ThreatType, Integer>comparingByValue().reversed())
                .limit(5)
                .map(entry -> new ThreatCount(entry.getKey().label(), entry.getValue()))
                .toList();

        return new SystemStats(
                analysisRepository.count(),
                analysisRepository.countByRiskLevel(RiskLevel.HIGH.name()),
                analysisRepository.countByRiskLevel(RiskLevel.MEDIUM.name()),
                analysisRepository.countByRiskLevel(RiskLevel.LOW.name()),
                commonThreats);
    }

    public record SystemStats(long totalAnalyses, long highRisk, long mediumRisk, long lowRisk, List<ThreatCount> commonThreats) {
    }

    public record ThreatCount(String threat, int count) {
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<ThreatType> fromJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<ThreatType>>() {
            });
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
