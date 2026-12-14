package com.example.buildpro.service;

import com.example.buildpro.model.RefreshToken;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.RefreshTokenRepository;
import com.example.buildpro.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private User testUser;
    private RefreshToken validToken;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(refreshTokenService, "refreshTokenDurationMs", 604800000L);

        testUser = new User();
        testUser.setId(1L);
        testUser.setEmail("user@gmail.com");
        testUser.setRole(User.Role.USER);

        validToken = new RefreshToken();
        validToken.setId(10L);
        validToken.setUser(testUser);
        validToken.setToken("token-123");
        validToken.setExpiryDate(Instant.now().plusSeconds(3600));
    }

    @Test
    void findByToken_WhenExists_ReturnsToken() {
        when(refreshTokenRepository.findByToken("token-123")).thenReturn(Optional.of(validToken));

        Optional<RefreshToken> result = refreshTokenService.findByToken("token-123");

        assertTrue(result.isPresent());
        assertEquals("token-123", result.get().getToken());
    }

    @Test
    void findByToken_WhenMissing_ReturnsEmpty() {
        when(refreshTokenRepository.findByToken("missing")).thenReturn(Optional.empty());

        Optional<RefreshToken> result = refreshTokenService.findByToken("missing");

        assertTrue(result.isEmpty());
    }

    @Test
    void createRefreshToken_ValidUser_DeletesOldAndCreatesNewToken() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken created = refreshTokenService.createRefreshToken(1L);

        assertNotNull(created);
        assertEquals(testUser, created.getUser());
        assertNotNull(created.getToken());
        assertTrue(created.getExpiryDate().isAfter(Instant.now()));
        verify(refreshTokenRepository).deleteByUser(testUser);
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void createRefreshToken_UserNotFound_ThrowsRuntimeException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> refreshTokenService.createRefreshToken(99L));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void verifyExpiration_NotExpired_ReturnsToken() {
        RefreshToken result = refreshTokenService.verifyExpiration(validToken);

        assertEquals(validToken, result);
        verify(refreshTokenRepository, never()).delete(any());
    }

    @Test
    void verifyExpiration_Expired_DeletesTokenAndThrowsRuntimeException() {
        validToken.setExpiryDate(Instant.now().minusSeconds(60));

        assertThrows(RuntimeException.class, () -> refreshTokenService.verifyExpiration(validToken));
        verify(refreshTokenRepository).delete(validToken);
    }

    @Test
    void deleteByUserId_UserExists_DeletesAndReturnsCount() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(refreshTokenRepository.deleteByUser(testUser)).thenReturn(1);

        int count = refreshTokenService.deleteByUserId(1L);

        assertEquals(1, count);
        verify(refreshTokenRepository).deleteByUser(testUser);
    }

    @Test
    void deleteByUserId_UserMissing_ReturnsZero() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        int count = refreshTokenService.deleteByUserId(99L);

        assertEquals(0, count);
        verify(refreshTokenRepository, never()).deleteByUser(any());
    }
}
