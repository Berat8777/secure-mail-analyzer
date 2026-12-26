package com.mailanalyzer.repository;

import com.mailanalyzer.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findFirstByEmailIgnoreCaseOrderById(String email);

    boolean existsByEmailIgnoreCase(String email);
}
