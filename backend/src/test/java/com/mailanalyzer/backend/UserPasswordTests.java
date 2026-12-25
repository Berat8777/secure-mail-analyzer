package com.mailanalyzer.backend;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.UserRepository;
import com.mailanalyzer.service.AnalysisService;
import com.mailanalyzer.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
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
class UserPasswordTests {

	private static final String EMAIL = "password-test@example.com";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private UserService userService;

	@Autowired
	private AnalysisService analysisService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void registerHashesPasswordAndHidesItFromResponse() throws Exception {
		mockMvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + EMAIL + "\",\"username\":\"Test\",\"password\":\"plain-secret\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(EMAIL))
				.andExpect(jsonPath("$.password").doesNotExist());

		String stored = userRepository.findByEmail(EMAIL).orElseThrow().getPassword();
		assertNotEquals("plain-secret", stored);
		assertTrue(passwordEncoder.matches("plain-secret", stored));
	}

	@Test
	void registerRejectsMissingPassword() throws Exception {
		mockMvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + EMAIL + "\",\"username\":\"Test\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void historyDoesNotExposePassword() throws Exception {
		User user = saveUserWithPassword(passwordEncoder.encode("plain-secret"));
		analysisService.saveAnalysis(user, "MAIL", "content", "LOW", "[]");

		MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + EMAIL + "\",\"password\":\"plain-secret\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.password").doesNotExist())
				.andReturn().getRequest().getSession(false);

		mockMvc.perform(get("/api/analysis/history").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].user.email").value(EMAIL))
				.andExpect(jsonPath("$[0].user.password").doesNotExist());
	}

	@Test
	void existingPlainTextPasswordsAreHashedOnce() {
		saveUserWithPassword("plain-secret");

		assertEquals(1, userService.hashPlainTextPasswords());
		assertEquals(0, userService.hashPlainTextPasswords());
		assertTrue(passwordEncoder.matches("plain-secret",
				userRepository.findByEmail(EMAIL).orElseThrow().getPassword()));
	}

	private User saveUserWithPassword(String password) {
		User user = new User();
		user.setEmail(EMAIL);
		user.setUsername("Test");
		user.setPassword(password);
		return userRepository.save(user);
	}

}
