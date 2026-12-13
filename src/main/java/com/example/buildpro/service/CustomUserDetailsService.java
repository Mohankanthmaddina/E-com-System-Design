package com.example.buildpro.service;

import com.example.buildpro.model.User;
import com.example.buildpro.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Slf4j
@Service
public class CustomUserDetailsService implements UserDetailsService {
        private final UserRepository userRepository;

        public CustomUserDetailsService(UserRepository userRepository) {
                this.userRepository = userRepository;
        }

        @Override
        public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> {
                                        log.warn("Log_ID: {}, User Not Found : {}, message: {}", "CustomUserDetailsService404", email, "Suspicious_User");
                                        return new UsernameNotFoundException("User not found with email: " + email);
                                });

                log.info("Log_ID: {}, User Found : {}, message: {}", "CustomUserDetailsService200", email, "User_Loaded_By_Email");
                return new org.springframework.security.core.userdetails.User(
                                user.getEmail(),
                                user.getPassword(),
                                java.util.Collections
                                                .singletonList(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                                                "ROLE_" + user.getRole().name())));
        }

        public UserDetails loadUserById(Long id) throws UsernameNotFoundException {
                User user = userRepository.findById(id)
                                .orElseThrow(() -> {
                                        log.warn("Log_ID: {}, User Not Found : {}, message: {}", "CustomUserDetailsService404", id, "Suspicious_User");
                                        return new UsernameNotFoundException("User not found with id: " + id);
                                });

                log.info("Log_ID: {}, User Found : {}, message: {}", "CustomUserDetailsService200", id, "User_Loaded_By_Id");
                return new org.springframework.security.core.userdetails.User(
                                String.valueOf(user.getId()), // Use ID as username for Spring Security context
                                user.getPassword(),
                                java.util.Collections
                                                .singletonList(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                                                "ROLE_" + user.getRole().name())));
        }
}
