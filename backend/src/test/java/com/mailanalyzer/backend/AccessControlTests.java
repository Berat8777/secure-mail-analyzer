package com.mailanalyzer.backend;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.UserRepository;
import com.mailanalyzer.service.AnalysisService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
		alice = saveUser(ALICE, "USER");
		User bob = saveUser(BOB, "USER");
		saveUser(ADMIN, "ADMIN");
		analysisService.saveAnalysis(alice, "EMAIL", "alice content", "LOW", "[]");
		analysisService.saveAnalysis(bob, "EMAIL", "bob content", "LOW", "[]");
	}

	@Test
	void registerIgnoresRoleAndId() throws Exception {
		mockMvc.perform(postJson("/api/users/register", "{\"id\":" + alice.getId()
				+ ",\"role\":\"ADMIN\",\"email\":\"mallory@example.com\",\"username\":\"Mallory\",\"password\":\"x-secret\"}"))
				.andExpect(status().isOk());

		User mallory = userRepository.findByEmail("mallory@example.com").orElseThrow();
		assertEquals("USER", mallory.getRole());
		assertNotEquals(alice.getId(), mallory.getId());
		assertTrue(userRepository.findByEmail(ALICE).isPresent());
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
		mockMvc.perform(get("/api/analysis/stats").session(sessionFor(ADMIN))).andExpect(status().isOk());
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
