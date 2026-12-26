package com.mailanalyzer.controller;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.service.PasswordPolicy;
import com.mailanalyzer.service.RateLimiter;
import com.mailanalyzer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+");

    private final UserService userService;
    private final RateLimiter registrations = new RateLimiter(20, Duration.ofHours(1));

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request, HttpServletRequest http) {
        String email = request.email() == null ? "" : request.email().strip();
        String username = request.username() == null ? "" : request.username().strip();
        if (email.length() > 100 || !EMAIL.matcher(email).matches()) {
            return ResponseEntity.badRequest().body("Geçerli bir e-posta adresi girin.");
        }
        if (username.isEmpty() || username.length() > 50) {
            return ResponseEntity.badRequest().body("Kullanıcı adı 1 ile 50 karakter arasında olmalıdır.");
        }
        if (!PasswordPolicy.isAcceptable(request.password())) {
            return ResponseEntity.badRequest().body(PasswordPolicy.RULE);
        }
        if (!registrations.tryAcquire(http.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Çok fazla hesap oluşturuldu, lütfen daha sonra tekrar deneyin.");
        }

        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        user.setPassword(request.password());
        try {
            return ResponseEntity.ok(userService.registerUser(user));
        } catch (UserService.EmailAlreadyUsedException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
