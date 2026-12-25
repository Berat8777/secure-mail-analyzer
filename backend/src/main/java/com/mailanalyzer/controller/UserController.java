package com.mailanalyzer.controller;

import com.mailanalyzer.entity.User;
import com.mailanalyzer.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }


    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request) {
        if (isBlank(request.email()) || isBlank(request.username())) {
            return ResponseEntity.badRequest().body("E-posta adresi ve kullanıcı adı zorunludur.");
        }

        User user = new User();
        user.setEmail(request.email().trim());
        user.setUsername(request.username().trim());
        user.setPassword(request.password());

        try {
            User savedUser = userService.registerUser(user);
            return ResponseEntity.ok(savedUser);
        } catch (RuntimeException e) {
      
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}