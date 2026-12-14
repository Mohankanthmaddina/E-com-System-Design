package com.example.buildpro.service;

import com.example.buildpro.model.User;
import com.example.buildpro.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("John Doe");
        testUser.setEmail("john@gmail.com");
        testUser.setPassword("plainPassword");
        testUser.setRole(User.Role.USER);
        testUser.setIsVerified(true);
    }

    @Test
    void findByEmail_WhenUserExists_ReturnsUser() {
        when(userRepository.findByEmail("john@gmail.com")).thenReturn(Optional.of(testUser));

        Optional<User> result = userService.findByEmail("john@gmail.com");

        assertTrue(result.isPresent());
        assertEquals("john@gmail.com", result.get().getEmail());
        verify(userRepository).findByEmail("john@gmail.com");
    }

    @Test
    void findByEmail_WhenUserDoesNotExist_ReturnsEmpty() {
        when(userRepository.findByEmail("missing@gmail.com")).thenReturn(Optional.empty());

        Optional<User> result = userService.findByEmail("missing@gmail.com");

        assertTrue(result.isEmpty());
        verify(userRepository).findByEmail("missing@gmail.com");
    }

    @Test
    void getUserById_WhenUserExists_ReturnsUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        User result = userService.getUserById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        verify(userRepository).findById(1L);
    }

    @Test
    void getUserById_WhenUserDoesNotExist_ReturnsNull() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        User result = userService.getUserById(99L);

        assertNull(result);
        verify(userRepository).findById(99L);
    }

    @Test
    void createUser_EncodesPasswordAndSavesUser() {
        when(passwordEncoder.encode("plainPassword")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(1L);
            return u;
        });

        User saved = userService.createUser(testUser);

        assertNotNull(saved);
        assertEquals("encodedPassword", saved.getPassword());
        verify(passwordEncoder).encode("plainPassword");
        verify(userRepository).save(testUser);
    }

    @Test
    void updateUser_SavesAndReturnsUpdatedUser() {
        testUser.setName("Jane Doe");
        when(userRepository.save(testUser)).thenReturn(testUser);

        User updated = userService.updateUser(testUser);

        assertNotNull(updated);
        assertEquals("Jane Doe", updated.getName());
        verify(userRepository).save(testUser);
    }

    @Test
    void existsByEmail_ReturnsTrueOrFalse() {
        when(userRepository.existsByEmail("john@gmail.com")).thenReturn(true);
        when(userRepository.existsByEmail("none@gmail.com")).thenReturn(false);

        assertTrue(userService.existsByEmail("john@gmail.com"));
        assertFalse(userService.existsByEmail("none@gmail.com"));
    }

    @Test
    void findById_WhenUserExists_ReturnsOptionalUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        Optional<User> result = userService.findById(1L);

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().getId());
    }

    @Test
    void findById_WhenUserMissing_ReturnsEmpty() {
        when(userRepository.findById(2L)).thenReturn(Optional.empty());

        Optional<User> result = userService.findById(2L);

        assertTrue(result.isEmpty());
    }

    @Test
    void findAll_ReturnsAllUsers() {
        User secondUser = new User();
        secondUser.setId(2L);
        secondUser.setEmail("admin@gmail.com");
        secondUser.setRole(User.Role.ADMIN);

        when(userRepository.findAll()).thenReturn(List.of(testUser, secondUser));

        List<User> users = userService.findAll();

        assertEquals(2, users.size());
        verify(userRepository).findAll();
    }
}
