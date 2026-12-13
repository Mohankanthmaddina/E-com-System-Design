package com.example.buildpro.service;

import com.example.buildpro.model.User;
import com.example.buildpro.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.Optional;

@Slf4j
@Service
public class UserService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Optional<User> findByEmail(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "UserService404", email, "User_Not_Found_By_Email");
        } else {
            log.info("Log_ID: {}, User Found : {}, message: {}", "UserService200", email, "User_Found_By_Email");
        }
        return userOpt;
    }

    public User getUserById(Long id) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "UserService404", id, "Suspicious_User");
        } else {
            log.info("Log_ID: {}, User Found : {}, message: {}", "UserService200", id, "Trusted_User");
        }
        return user;
    }

    public User createUser(User user) {
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        User savedUser = userRepository.save(user);
        log.info("Log_ID: {}, User : {}, message: {}", "UserService201", savedUser.getId(), "User_Created_Successfully");
        return savedUser;
    }

    public User updateUser(User user) {
        User updatedUser = userRepository.save(user);
        log.info("Log_ID: {}, User : {}, message: {}", "UserService200", updatedUser.getId(), "User_Updated_Successfully");
        return updatedUser;
    }

    public boolean existsByEmail(String email) {
        boolean exists = userRepository.existsByEmail(email);
        log.info("Log_ID: {}, Email : {}, message: {}", "UserService200", email, "Exists_By_Email_" + exists);
        return exists;
    }

    public Optional<User> findById(Long id) {
        Optional<User> userOpt = userRepository.findById(id);
        if (userOpt.isEmpty()) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "UserService404", id, "Suspicious_User");
        } else {
            log.info("Log_ID: {}, User Found : {}, message: {}", "UserService200", id, "Trusted_User");
        }
        return userOpt;
    }

    public java.util.List<User> findAll() {
        java.util.List<User> users = userRepository.findAll();
        log.info("Log_ID: {}, Count : {}, message: {}", "UserService200", users.size(), "All_Users_Retrieved");
        return users;
    }
}
