package com.mailanalyzer.service;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern BCRYPT_HASH = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }


    public User registerUser(User user) {
        // E-posta daha önce kullanılmış mı kontrol et
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new RuntimeException("Bu e-posta adresi zaten kullanılıyor!");
        }

        if (user.getPassword() == null || user.getPassword().isBlank()) {
            throw new RuntimeException("Şifre boş olamaz!");
        }

        user.setPassword(passwordEncoder.encode(user.getPassword()));
        return userRepository.save(user);
    }

    // Eski sürümden kalan düz metin şifreleri hash'ler, zaten hash'li olanlara dokunmaz
    @Transactional
    public int hashPlainTextPasswords() {
        int updated = 0;
        for (User user : userRepository.findAll()) {
            if (!BCRYPT_HASH.matcher(user.getPassword()).matches()) {
                user.setPassword(passwordEncoder.encode(user.getPassword()));
                updated++;
            }
        }
        return updated;
    }

    // E-posta ile kullanıcı bulma mantığı
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }
}