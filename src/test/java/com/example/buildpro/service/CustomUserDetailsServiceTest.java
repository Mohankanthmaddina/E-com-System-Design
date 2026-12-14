package com.example.buildpro.service;

import com.example.buildpro.model.User;
import com.example.buildpro.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(42L);
        testUser.setEmail("user@gmail.com");
        testUser.setPassword("encodedPwd");
        testUser.setName("Test User");
        testUser.setRole(User.Role.USER);
    }

    @Test
    void loadUserByUsername_WhenFound_ReturnsUserDetailsWithEmailAndRole() {
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(testUser));

        UserDetails details = customUserDetailsService.loadUserByUsername("user@gmail.com");

        assertEquals("user@gmail.com", details.getUsername());
        assertEquals("encodedPwd", details.getPassword());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_USER")));
    }

    @Test
    void loadUserByUsername_WhenNotFound_ThrowsUsernameNotFoundException() {
        when(userRepository.findByEmail("missing@gmail.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> customUserDetailsService.loadUserByUsername("missing@gmail.com"));
    }

    @Test
    void loadUserById_WhenFound_ReturnsUserDetailsWithIdAsUsername() {
        testUser.setRole(User.Role.ADMIN);
        when(userRepository.findById(42L)).thenReturn(Optional.of(testUser));

        UserDetails details = customUserDetailsService.loadUserById(42L);

        assertEquals("42", details.getUsername());
        assertEquals("encodedPwd", details.getPassword());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    void loadUserById_WhenNotFound_ThrowsUsernameNotFoundException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> customUserDetailsService.loadUserById(99L));
    }
}
