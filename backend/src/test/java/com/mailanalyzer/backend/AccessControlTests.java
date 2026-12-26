package com.mailanalyzer.backend;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.UserRepository;
import com.mailanalyzer.service.AnalysisResult;
import com.mailanalyzer.service.AnalysisService;
import com.mailanalyzer.service.ContentType;
import com.mailanalyzer.service.LlmService;
import com.mailanalyzer.service.RiskLevel;
import com.mailanalyzer.service.ThreatType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccessControlTests {

	private static final String ALICE = "alice@example.com";
	private static final String BOB = "bob@example.com";
	private static final String ADMIN = "admin@example.com";
	private static final String PASSWORD = "correct-password";

	// Testler dışarıya istek atmaz. Taklit nesne null döndüğü için her testte yanıt verilir.
	@MockitoBean
	private LlmService llmService;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private AnalysisService analysisService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private User alice;

	@BeforeEach
	void createUsers() {
		when(llmService.analyze(any(), any())).thenReturn(new AnalysisResult(
				RiskLevel.LOW, List.of("ok"), List.of(ThreatType.URGENCY), AnalysisResult.Source.AI));
		alice = saveUser(ALICE, "USER");
		User bob = saveUser(BOB, "USER");
		saveUser(ADMIN, "ADMIN");
		analysisService.analyzeAndSave(alice, ContentType.EMAIL, "alice content");
		analysisService.analyzeAndSave(bob, ContentType.EMAIL, "bob content");
	}

	@Test
	void registerIgnoresRoleAndId() throws Exception {
		mockMvc.perform(postJson("/api/users/register", "{\"id\":" + alice.getId()
				+ ",\"role\":\"ADMIN\",\"email\":\"mallory@example.com\",\"username\":\"Mallory\",\"password\":\"x-secret\"}"))
				.andExpect(status().isOk());

		User mallory = userRepository.findFirstByEmailIgnoreCaseOrderById("mallory@example.com").orElseThrow();
		assertEquals("USER", mallory.getRole());
		assertNotEquals(alice.getId(), mallory.getId());
		assertTrue(userRepository.findFirstByEmailIgnoreCaseOrderById(ALICE).isPresent());
	}

	@Test
	void requestsWithoutLoginAreRejected() throws Exception {
		mockMvc.perform(get("/api/analysis/history").param("email", ALICE)).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/analysis/stats")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
		mockMvc.perform(postJson("/api/analysis/save", "{\"email\":\"" + ALICE + "\",\"content\":\"x\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void wrongCredentialsAreRejected() throws Exception {
		login(ALICE, "wrong").andExpect(status().isUnauthorized());
		login("nobody@example.com", PASSWORD).andExpect(status().isUnauthorized());
		mockMvc.perform(postJson("/api/auth/login", "{}")).andExpect(status().isUnauthorized());
	}

	@Test
	void historyReturnsOnlyOwnAnalysesEvenWhenAnotherEmailIsSent() throws Exception {
		mockMvc.perform(get("/api/analysis/history").param("email", BOB).session(sessionFor(ALICE)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].content").value("alice content"));
	}

	@Test
	void statsAreOnlyForAdmins() throws Exception {
		mockMvc.perform(get("/api/analysis/stats").session(sessionFor(ALICE))).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/analysis/stats").session(sessionFor(ADMIN)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.commonThreats[?(@.threat == 'Aciliyet baskısı')]").exists());
	}

	@Test
	void logoutEndsTheSession() throws Exception {
		MockHttpSession session = sessionFor(ALICE);
		mockMvc.perform(get("/api/auth/me").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(ALICE));

		mockMvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isNoContent());
		assertTrue(session.isInvalid());
	}

	@Test
	void demoAccountsAreOffByDefault() {
		assertTrue(userRepository.findFirstByEmailIgnoreCaseOrderById("admin@analyzer.example").isEmpty());
	}

	@Test
	void invalidAnalysisRequestsAreRejected() throws Exception {
		MockHttpSession session = sessionFor(BOB);
		for (String body : new String[] { "{}", "{\"content\":\" \"}", "{\"content\":\"x\",\"contentType\":\"PDF\"}",
				"{\"content\":\"" + "x".repeat(20_001) + "\"}" }) {
			mockMvc.perform(postJson("/api/analysis/save", body).session(session)).andExpect(status().isBadRequest());
		}
	}

	@Test
	void theResponseSaysWhenTheAiWasUnavailable() throws Exception {
		when(llmService.analyze(any(), any())).thenThrow(new LlmService.LlmException("down", null));
		mockMvc.perform(postJson("/api/analysis/save", "{\"contentType\":\"URL\",\"content\":\"https://g00gle.com\"}")
				.session(sessionFor(BOB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("RULES"))
				.andExpect(jsonPath("$.riskLevel").value("HIGH"));
	}

	@Test
	void loginAndAnalysisAreRateLimited() throws Exception {
		saveUser("limited@example.com", "USER");
		MockHttpSession session = sessionFor("limited@example.com");
		for (int i = 0; i < 10; i++) {
			mockMvc.perform(postJson("/api/analysis/save", "{\"content\":\"x\"}").session(session)).andExpect(status().isOk());
		}
		mockMvc.perform(postJson("/api/analysis/save", "{\"content\":\"x\"}").session(session))
				.andExpect(status().isTooManyRequests());

		for (int i = 0; i < 9; i++) {
			login("limited@example.com", "wrong").andExpect(status().isUnauthorized());
		}
		login("limited@example.com", PASSWORD).andExpect(status().isTooManyRequests());
	}

	private User saveUser(String email, String role) {
		User user = new User();
		user.setEmail(email);
		user.setUsername(email);
		user.setPassword(passwordEncoder.encode(PASSWORD));
		user.setRole(role);
		return userRepository.save(user);
	}

	private ResultActions login(String email, String password) throws Exception {
		return mockMvc.perform(postJson("/api/auth/login",
				"{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
	}

	private MockHttpSession sessionFor(String email) throws Exception {
		return (MockHttpSession) login(email, PASSWORD).andExpect(status().isOk())
				.andReturn().getRequest().getSession(false);
	}

	private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder postJson(String url, String body) {
		return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
	}

}
