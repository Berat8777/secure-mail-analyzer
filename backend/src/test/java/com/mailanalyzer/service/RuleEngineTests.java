package com.mailanalyzer.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleEngineTests {

	private final RuleEngine engine = new RuleEngine();

	@ParameterizedTest
	@ValueSource(strings = {
			"https://github.com/Berat8777/crew-desk",
			"https://www.google.com/search?q=hava",
			"https://accounts.google.com/signin/v2/identifier?continue=abc",
			"www.paypal.com",
			"https://www.isbank.com.tr/giris",
			"https://pineapple.com",
	})
	void ordinaryAddressesAreLowRisk(String url) {
		assertEquals(RiskLevel.LOW, engine.analyze(url, ContentType.URL).riskLevel());
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"https://g00gle.com",
			"https://goolge.com",
			"https://paypa1-login.com",
			"https://garanti-giris.com",
			"https://paypal.com@evil.top",
			"https://mail.google.com.evil.xyz/login",
			"http://novabank-hesap-dogrulama.example/giris",
	})
	void imitationsAreHighRisk(String url) {
		assertEquals(RiskLevel.HIGH, engine.analyze(url, ContentType.URL).riskLevel());
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"HIGH   | Hesabınız askıya alındı. Hemen https://ptt-kargo.top adresinden kart bilgilerinizi girin.",
			"HIGH   | Your account is suspended. Confirm your card at https://paypa1.com now",
			"HIGH   | HESABINIZ BLOKE EDİLDİ! ACİL ŞİFRENİZİ GİRİN",
			"MEDIUM | YOUR ACCOUNT WILL BE CLOSED WITHIN 24 HOURS",
			"LOW    | Acil toplantı saat 15.00'te",
			"LOW    | Merhaba ekip, toplantı notları: https://github.com/x/y",
	})
	void emails(RiskLevel expected, String content) {
		assertEquals(expected, engine.analyze(content, ContentType.EMAIL).riskLevel());
	}

	@Test
	void findingNothingIsNotReportedAsSafe() {
		AnalysisResult result = engine.analyze("https://example.com", ContentType.URL);
		assertEquals(AnalysisResult.Source.RULES, result.source());
		assertTrue(result.threatTypes().isEmpty());
		assertTrue(result.reasons().getFirst().contains("güvenli olduğu anlamına gelmez"));
	}

	@Test
	void theAiCannotTalkAHighRiskDownToLow() {
		AnalysisResult rules = engine.analyze("https://g00gle.com", ContentType.URL);
		AnalysisResult ai = new AnalysisResult(RiskLevel.LOW, List.of("Güvenli"), List.of(), AnalysisResult.Source.AI);
		AnalysisResult combined = AnalysisService.combine(ai, rules);
		assertEquals(RiskLevel.MEDIUM, combined.riskLevel());
		assertTrue(combined.threatTypes().contains(ThreatType.BRAND_IMPERSONATION));
	}
}
