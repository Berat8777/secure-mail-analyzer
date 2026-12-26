package com.mailanalyzer.controller;

import com.mailanalyzer.service.RateLimiter;
import com.mailanalyzer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Duration;
import java.util.Locale;

// Çıkış (/api/auth/logout) SecurityConfig içinde tanımlıdır.
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    // Adres ve hesap başına: tek bir hesabın şifresi denenerek bulunamasın.
    private final RateLimiter attemptsPerAccount = new RateLimiter(10, Duration.ofMinutes(10));
    // Yalnızca adres başına: aynı şifre çok sayıda hesapta denenemesin.
    private final RateLimiter attemptsPerAddress = new RateLimiter(100, Duration.ofMinutes(10));
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public AuthController(AuthenticationManager authenticationManager, UserService userService) {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        String email = login.email() == null ? "" : login.email().trim();
        String address = request.getRemoteAddr();
        if (!attemptsPerAddress.tryAcquire(address)
                || !attemptsPerAccount.tryAcquire(address + "|" + email.toLowerCase(Locale.ROOT))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Çok fazla giriş denemesi yapıldı, lütfen daha sonra tekrar deneyin.");
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, login.password()));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("E-posta adresi veya şifre hatalı.");
        }

        // Oturum sabitleme saldırısına karşı girişte oturum kimliğini yenile
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return currentUser(authentication);
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Principal principal) {
        return currentUser(principal);
    }

    private ResponseEntity<?> currentUser(Principal principal) {
        return userService.findByEmail(principal.getName())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }
}
