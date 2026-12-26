package com.mailanalyzer;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.UserRepository;
import com.mailanalyzer.service.PasswordPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Yerel deneme hesapları. Yalnızca app.demo-users.enabled=true iken eklenir ve şifresi
 * ortam değişkeninden gelir: herkese açık koddaki sabit bir şifre, uygulamayı ilk
 * çalıştıran herkesin bildiği bir yönetici hesabı demektir.
 */
@Component
@ConditionalOnProperty(name = "app.demo-users.enabled", havingValue = "true")
class DemoUsers implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUsers.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    DemoUsers(UserRepository userRepository, PasswordEncoder passwordEncoder,
              @Value("${app.demo-users.password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (!PasswordPolicy.isAcceptable(password)) {
            throw new IllegalStateException("DEMO_USERS_ENABLED=true iken DEMO_USER_PASSWORD gerekli. " + PasswordPolicy.RULE);
        }
        add("test@analyzer.example", "Test User", "USER");
        add("admin@analyzer.example", "Admin User", "ADMIN");
        log.warn("Deneme hesapları açık. Uygulamayı internete açmadan önce DEMO_USERS_ENABLED değerini kapatın.");
    }

    private void add(String email, String username, String role) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        User user = new User();
        user.setEmail(email);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        userRepository.save(user);
    }
}
