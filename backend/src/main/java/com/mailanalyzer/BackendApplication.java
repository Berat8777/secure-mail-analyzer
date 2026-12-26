package com.mailanalyzer;

import com.mailanalyzer.service.UserService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

    /** Eski sürümlerde düz metin saklanan şifreleri hash'ler. */
    @Bean
    CommandLineRunner hashOldPasswords(UserService userService) {
        return args -> userService.hashPlainTextPasswords();
    }
}
