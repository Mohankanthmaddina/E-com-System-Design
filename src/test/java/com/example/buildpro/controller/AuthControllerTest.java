package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.dto.LoginRequest;
import com.example.buildpro.dto.OTPRequest;
import com.example.buildpro.dto.RegisterRequest;
import com.example.buildpro.model.OTP;
import com.example.buildpro.model.PendingRegistration;
import com.example.buildpro.model.RefreshToken;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AuthService;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.RefreshTokenService;
import com.example.buildpro.service.UserService;
import com.example.buildpro.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private User verifiedUser;

    @BeforeEach
    void setUp() {
        verifiedUser = new User();
        verifiedUser.setId(1L);
        verifiedUser.setName("John Doe");
        verifiedUser.setEmail("john@gmail.com");
        verifiedUser.setPassword("encoded");
        verifiedUser.setRole(User.Role.USER);
        verifiedUser.setIsVerified(true);
    }

    @Test
    void login_ValidCredentials_ReturnsTokensAndCookies() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("john@gmail.com");
        req.setPassword("pass123");
        req.setRole("USER");

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken("refresh-xyz");
        refreshToken.setUser(verifiedUser);
        refreshToken.setExpiryDate(Instant.now().plusSeconds(3600));

        Authentication auth = mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(userService.findByEmail("john@gmail.com")).thenReturn(Optional.of(verifiedUser));
        when(jwtUtil.generateToken(1L, "USER")).thenReturn("jwt-abc");
        when(refreshTokenService.createRefreshToken(1L)).thenReturn(refreshToken);

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-abc"))
                .andExpect(jsonPath("$.message").value("Login successful"))
                .andExpect(jsonPath("$.redirectUrl").value("/homepage"))
                .andExpect(jsonPath("$.user.id").value(1))
                .andExpect(cookie().value("authToken", "jwt-abc"))
                .andExpect(cookie().value("refreshToken", "refresh-xyz"));
    }

    @Test
    void login_InvalidCredentials_ReturnsBadRequest() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("john@gmail.com");
        req.setPassword("wrong");
        req.setRole("USER");

        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("invalid_credentials"));
    }

    @Test
    void login_UnverifiedUser_ReturnsBadRequest() throws Exception {
        verifiedUser.setIsVerified(false);
        LoginRequest req = new LoginRequest();
        req.setEmail("john@gmail.com");
        req.setPassword("pass123");
        req.setRole("USER");

        when(authenticationManager.authenticate(any())).thenReturn(mock(Authentication.class));
        when(userService.findByEmail("john@gmail.com")).thenReturn(Optional.of(verifiedUser));

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("user_pending"));
    }

    @Test
    void login_RoleMismatch_ReturnsBadRequest() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("john@gmail.com");
        req.setPassword("pass123");
        req.setRole("ADMIN");

        when(authenticationManager.authenticate(any())).thenReturn(mock(Authentication.class));
        when(userService.findByEmail("john@gmail.com")).thenReturn(Optional.of(verifiedUser));

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("role_mismatch"));
    }

    @Test
    @WithMockUser(username = "1", roles = "USER")
    void refreshToken_MissingCookie_ReturnsForbidden() throws Exception {
        mockMvc.perform(post("/refresh-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Refresh Token is missing!"));
    }

    @Test
    @WithMockUser(username = "1", roles = "USER")
    void refreshToken_ValidCookie_ReturnsNewAccessToken() throws Exception {
        RefreshToken token = new RefreshToken();
        token.setToken("valid-refresh");
        token.setUser(verifiedUser);
        token.setExpiryDate(Instant.now().plusSeconds(3600));

        when(refreshTokenService.findByToken("valid-refresh")).thenReturn(Optional.of(token));
        when(refreshTokenService.verifyExpiration(token)).thenReturn(token);
        when(jwtUtil.generateToken(1L, "USER")).thenReturn("new-jwt-token");

        mockMvc.perform(post("/refresh-token").cookie(new Cookie("refreshToken", "valid-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-jwt-token"))
                .andExpect(jsonPath("$.refreshToken").value("valid-refresh"))
                .andExpect(cookie().value("authToken", "new-jwt-token"));
    }

    @Test
    void forgotPassword_ValidEmail_ReturnsOk() throws Exception {
        when(authService.initiatePasswordReset("john@gmail.com")).thenReturn(true);

        mockMvc.perform(post("/forgot-password").param("email", "john@gmail.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.email").value("john@gmail.com"))
                .andExpect(jsonPath("$.type").value("reset"));
    }

    @Test
    void forgotPassword_UnknownEmail_ReturnsBadRequest() throws Exception {
        when(authService.initiatePasswordReset("unknown@gmail.com")).thenReturn(false);

        mockMvc.perform(post("/forgot-password").param("email", "unknown@gmail.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Email not found or not verified"));
    }

    @Test
    void resetPassword_SuccessAndFailure() throws Exception {
        when(authService.resetPassword("john@gmail.com", "123456", "newPass")).thenReturn(true);
        when(authService.resetPassword("john@gmail.com", "000000", "newPass")).thenReturn(false);

        mockMvc.perform(post("/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "john@gmail.com",
                                "otpCode", "123456",
                                "newPassword", "newPass"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        mockMvc.perform(post("/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "john@gmail.com",
                                "otpCode", "000000",
                                "newPassword", "newPass"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("FAIL"));
    }

    @Test
    void verifyOTP_ValidAndInvalid() throws Exception {
        OTPRequest validReq = new OTPRequest();
        validReq.setEmail("john@gmail.com");
        validReq.setOtpCode("123456");
        validReq.setPurpose(OTP.Purpose.REGISTRATION);

        when(authService.verifyOTP("john@gmail.com", "123456", OTP.Purpose.REGISTRATION)).thenReturn(true);
        when(authService.verifyOTP("john@gmail.com", "999999", OTP.Purpose.REGISTRATION)).thenReturn(false);

        mockMvc.perform(post("/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(content().string("OTP verified successfully"));

        validReq.setOtpCode("999999");
        mockMvc.perform(post("/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid or expired OTP"));
    }

    @Test
    void register_ValidRequest_ReturnsOk() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("newuser@gmail.com");
        req.setPassword("pass123");
        req.setName("New User");
        req.setRole("USER");

        PendingRegistration pending = new PendingRegistration(
                "newuser@gmail.com", "encoded", "New User", User.Role.USER, "123456", LocalDateTime.now().plusMinutes(10));

        when(userService.existsByEmail("newuser@gmail.com")).thenReturn(false);
        when(authService.registerUser(any(User.class))).thenReturn(pending);

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.email").value("newuser@gmail.com"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void register_DuplicateEmail_ReturnsBadRequest() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("existing@gmail.com");
        req.setPassword("pass123");
        req.setName("Existing");
        req.setRole("USER");

        when(userService.existsByEmail("existing@gmail.com")).thenReturn(true);

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("email_exists"));
    }

    @Test
    void register_InvalidEmailFormat_ReturnsBadRequest() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("user@invalid-domain.org");
        req.setPassword("pass123");
        req.setName("User");
        req.setRole("USER");

        when(userService.existsByEmail("user@invalid-domain.org")).thenReturn(false);

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("email_invalid"));
    }

    @Test
    void resendOTP_PendingExists_ReturnsOk() throws Exception {
        PendingRegistration pending = new PendingRegistration(
                "john@gmail.com", "encoded", "John", User.Role.USER, "111111", LocalDateTime.now().plusMinutes(10));

        when(authService.hasPendingRegistration("john@gmail.com")).thenReturn(true);
        when(authService.getPendingRegistration("john@gmail.com")).thenReturn(Optional.of(pending));
        when(authService.generateOTP()).thenReturn("654321");

        mockMvc.perform(post("/resend-otp-submit").param("email", "john@gmail.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.role").value("USER"));

        verify(authService).updatePendingRegistrationOTP("john@gmail.com", "654321");
        verify(authService).sendOTPEmail("john@gmail.com", "654321", OTP.Purpose.REGISTRATION);
    }

    @Test
    void registrationVerification_ValidAndMissingFields() throws Exception {
        when(authService.verifyOTP("john@gmail.com", "123456", OTP.Purpose.REGISTRATION)).thenReturn(true);

        mockMvc.perform(post("/registration-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "john@gmail.com", "otp", "123456"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/registration-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "", "otp", "123456"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("email_required"));
    }

    @Test
    @WithMockUser(username = "1", roles = "USER")
    void getCurrentUser_AuthenticatedById_ReturnsUserSummary() throws Exception {
        when(userService.findById(1L)).thenReturn(Optional.of(verifiedUser));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("John Doe"))
                .andExpect(jsonPath("$.email").value("john@gmail.com"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void getCurrentUser_Unauthenticated_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Not authenticated"));
    }

    @Test
    void logout_ClearsAuthCookies() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"))
                .andExpect(cookie().maxAge("authToken", 0))
                .andExpect(cookie().maxAge("refreshToken", 0));
    }
}
