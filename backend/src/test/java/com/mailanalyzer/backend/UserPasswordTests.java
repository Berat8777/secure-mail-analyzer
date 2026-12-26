package com.mailanalyzer.backend;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.UserRepository;
import com.mailanalyzer.service.AnalysisService;
import com.mailanalyzer.service.ContentType;
import com.mailanalyzer.service.LlmService;
import com.mailanalyzer.service.UserService;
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
import org.springframework.transaction.annotation.Transactional;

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
class UserPasswordTests {

	private static final String EMAIL = "password-test@example.com";

	// Testler dışarıya istek atmaz. Taklit nesne null döndüğü için her testte yanıt verilir.
	@MockitoBean
	private LlmService llmService;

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

	@BeforeEach
	void aiIsDown() {
		when(llmService.analyze(any(), any())).thenThrow(new LlmService.LlmException("down", null));
	}

	@Test
	void registerHashesPasswordAndHidesItFromResponse() throws Exception {
		mockMvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + EMAIL + "\",\"username\":\"Test\",\"password\":\"plain-secret\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(EMAIL))
				.andExpect(jsonPath("$.password").doesNotExist());

		String stored = userRepository.findFirstByEmailIgnoreCaseOrderById(EMAIL).orElseThrow().getPassword();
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
	void registerRejectsWeakPasswordsAndBadAddresses() throws Exception {
		for (String body : new String[] {
				"{\"email\":\"" + EMAIL + "\",\"username\":\"Test\",\"password\":\"123456\"}",
				"{\"email\":\"not-an-address\",\"username\":\"Test\",\"password\":\"long-enough\"}",
				"{\"email\":\"" + EMAIL + "\",\"username\":\"" + "x".repeat(51) + "\",\"password\":\"long-enough\"}" }) {
			mockMvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON).content(body))
					.andExpect(status().isBadRequest());
		}
	}

	@Test
	void theSameAddressInOtherLettersIsNotANewAccount() throws Exception {
		saveUserWithPassword(passwordEncoder.encode("plain-secret"));
		mockMvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + EMAIL.toUpperCase() + "\",\"username\":\"Test\",\"password\":\"long-enough\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void historyDoesNotExposeTheUser() throws Exception {
		User user = saveUserWithPassword(passwordEncoder.encode("plain-secret"));
		analysisService.analyzeAndSave(user, ContentType.EMAIL, "content");

		MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + EMAIL + "\",\"password\":\"plain-secret\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.password").doesNotExist())
				.andReturn().getRequest().getSession(false);

		mockMvc.perform(get("/api/analysis/history").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].content").value("content"))
				.andExpect(jsonPath("$[0].user").doesNotExist());
	}

	@Test
	void existingPlainTextPasswordsAreHashedOnce() {
		saveUserWithPassword("plain-secret");

		assertEquals(1, userService.hashPlainTextPasswords());
		assertEquals(0, userService.hashPlainTextPasswords());
		assertTrue(passwordEncoder.matches("plain-secret",
				userRepository.findFirstByEmailIgnoreCaseOrderById(EMAIL).orElseThrow().getPassword()));
	}

	private User saveUserWithPassword(String password) {
		User user = new User();
		user.setEmail(EMAIL);
		user.setUsername("Test");
		user.setPassword(password);
		return userRepository.save(user);
	}

}
