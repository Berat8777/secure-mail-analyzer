package com.mailanalyzer.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LlmServiceTests {

	private final LlmService service = new LlmService("key", "http://localhost:1/unused");

	@Test
	void parsesAValidAnswerAndDropsUnknownThreats() {
		AnalysisResult result = service.parse("""
				{"riskLevel":"HIGH","riskReasons":["Şifre istiyor"," "],"threatTypes":["CREDENTIAL_REQUEST","MADE_UP"]}""");
		assertEquals(RiskLevel.HIGH, result.riskLevel());
		assertEquals(List.of("Şifre istiyor"), result.reasons());
		assertEquals(List.of(ThreatType.CREDENTIAL_REQUEST), result.threatTypes());
		assertEquals(AnalysisResult.Source.AI, result.source());
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "not json", "{}", "{\"riskLevel\":\"SAFE\"}", "[]" })
	void anythingElseIsAnErrorRatherThanAGuess(String answer) {
		assertThrows(LlmService.LlmException.class, () -> service.parse(answer));
	}

	@Test
	void anUnreachableServiceIsReportedAsLlmException() {
		assertThrows(LlmService.LlmException.class, () -> service.analyze("x", ContentType.EMAIL));
	}
}
