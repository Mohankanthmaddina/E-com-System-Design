package com.example.buildpro.service;

import com.example.buildpro.model.RefreshToken;
import com.example.buildpro.repository.RefreshTokenRepository;
import com.example.buildpro.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class RefreshTokenService {
    @Value(value = "${jwt.refresh.expiration:604800000}") // Default 7 days
    private Long refreshTokenDurationMs;

    private final RefreshTokenRepository refreshTokenRepository;

    private final UserRepository userRepository;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, UserRepository userRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
    }

    public Optional<RefreshToken> findByToken(String token) {
        Optional<RefreshToken> tokenOpt = refreshTokenRepository.findByToken(token);
        if (tokenOpt.isEmpty()) {
            log.warn("Log_ID: {}, Token : {}, message: {}", "RefreshTokenService404", "missing_or_invalid", "Refresh_Token_Not_Found");
        } else {
            log.info("Log_ID: {}, User : {}, message: {}", "RefreshTokenService200", tokenOpt.get().getUser().getId(), "Refresh_Token_Found");
        }
        return tokenOpt;
    }

    @Transactional
    public RefreshToken createRefreshToken(Long userId) {
        com.example.buildpro.model.User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("Log_ID: {}, User Not Found : {}, message: {}", "RefreshTokenService404", userId, "Suspicious_User");
                    return new RuntimeException("User not found: " + userId);
                });

        // Delete any existing refresh token for this user to avoid unique constraint
        // violations
        refreshTokenRepository.deleteByUser(user);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setExpiryDate(Instant.now().plusMillis(refreshTokenDurationMs));
        refreshToken.setToken(UUID.randomUUID().toString());

        RefreshToken saved = refreshTokenRepository.save(refreshToken);
        log.info("Log_ID: {}, User : {}, message: {}", "RefreshTokenService201", userId, "Refresh_Token_Created");
        return saved;
    }

    public RefreshToken verifyExpiration(RefreshToken token) {
        if (token.getExpiryDate().compareTo(Instant.now()) < 0) {
            refreshTokenRepository.delete(token);
            log.warn("Log_ID: {}, User : {}, message: {}", "RefreshTokenService401", token.getUser() != null ? token.getUser().getId() : null, "Refresh_Token_Expired");
            throw new RuntimeException(
                    token.getToken() + " Refresh token was expired. Please make a new signin request");
        }
        log.info("Log_ID: {}, User : {}, message: {}", "RefreshTokenService200", token.getUser() != null ? token.getUser().getId() : null, "Refresh_Token_Verified");
        return token;
    }

    @Transactional
    public int deleteByUserId(Long userId) {
        Optional<com.example.buildpro.model.User> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "RefreshTokenService404", userId, "Suspicious_User");
            return 0;
        }
        int deleted = refreshTokenRepository.deleteByUser(userOpt.get());
        log.info("Log_ID: {}, User : {}, message: {}", "RefreshTokenService200", userId, "Refresh_Tokens_Deleted_Count_" + deleted);
        return deleted;
    }
}
