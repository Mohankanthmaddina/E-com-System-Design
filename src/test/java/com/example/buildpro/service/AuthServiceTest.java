package com.example.buildpro.service;

import com.example.buildpro.model.OTP;
import com.example.buildpro.model.PendingRegistration;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.OTPRepository;
import com.example.buildpro.repository.PendingRegistrationRepository;
import com.example.buildpro.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OTPRepository otpRepository;

    @Mock
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    private User regularUser;

    @BeforeEach
    void setUp() {
        regularUser = new User();
        regularUser.setId(1L);
        regularUser.setEmail("user@gmail.com");
        regularUser.setPassword("secret123");
        regularUser.setName("Test User");
        regularUser.setRole(User.Role.USER);
        regularUser.setIsVerified(true);
    }

    @Test
    void registerUser_ValidEmail_SavesPendingRegistrationAndSendsOtp() {
        when(passwordEncoder.encode("secret123")).thenReturn("encodedSecret");
        when(pendingRegistrationRepository.save(any(PendingRegistration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PendingRegistration result = authService.registerUser(regularUser);

        assertNotNull(result);
        assertEquals("user@gmail.com", result.getEmail());
        assertEquals("encodedSecret", result.getEncodedPassword());
        assertEquals(User.Role.USER, result.getRole());
        assertEquals(6, result.getOtpCode().length());
        verify(emailService).sendOTPEmail(eq("user@gmail.com"), eq(result.getOtpCode()), eq(OTP.Purpose.REGISTRATION));
    }

    @Test
    void registerUser_InvalidEmail_ThrowsIllegalArgumentException() {
        regularUser.setEmail("invalid-email");

        assertThrows(IllegalArgumentException.class, () -> authService.registerUser(regularUser));
        verifyNoInteractions(pendingRegistrationRepository);
        verifyNoInteractions(emailService);
    }

    @Test
    void verifyOTP_Registration_NoPendingData_ReturnsFalse() {
        when(pendingRegistrationRepository.findById("user@gmail.com")).thenReturn(Optional.empty());

        boolean verified = authService.verifyOTP("user@gmail.com", "123456", OTP.Purpose.REGISTRATION);

        assertFalse(verified);
    }

    @Test
    void verifyOTP_Registration_WrongCode_ReturnsFalse() {
        PendingRegistration pending = new PendingRegistration(
                "user@gmail.com", "encoded", "Test User", User.Role.USER, "654321", LocalDateTime.now().plusMinutes(5));
        when(pendingRegistrationRepository.findById("user@gmail.com")).thenReturn(Optional.of(pending));

        boolean verified = authService.verifyOTP("user@gmail.com", "123456", OTP.Purpose.REGISTRATION);

        assertFalse(verified);
        verify(userRepository, never()).save(any());
    }

    @Test
    void verifyOTP_Registration_ExpiredCode_DeletesPendingAndReturnsFalse() {
        PendingRegistration pending = new PendingRegistration(
                "user@gmail.com", "encoded", "Test User", User.Role.USER, "123456", LocalDateTime.now().minusMinutes(1));
        when(pendingRegistrationRepository.findById("user@gmail.com")).thenReturn(Optional.of(pending));

        boolean verified = authService.verifyOTP("user@gmail.com", "123456", OTP.Purpose.REGISTRATION);

        assertFalse(verified);
        verify(pendingRegistrationRepository).delete(pending);
        verify(userRepository, never()).save(any());
    }

    @Test
    void verifyOTP_Registration_ValidUser_CreatesVerifiedUserAndDeletesPending() {
        PendingRegistration pending = new PendingRegistration(
                "user@gmail.com", "encoded", "Test User", User.Role.USER, "123456", LocalDateTime.now().plusMinutes(5));
        when(pendingRegistrationRepository.findById("user@gmail.com")).thenReturn(Optional.of(pending));

        boolean verified = authService.verifyOTP("user@gmail.com", "123456", OTP.Purpose.REGISTRATION);

        assertTrue(verified);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertTrue(userCaptor.getValue().getIsVerified());
        assertEquals(User.Role.USER, userCaptor.getValue().getRole());
        verify(pendingRegistrationRepository).delete(pending);
    }

    @Test
    void verifyOTP_Registration_FirstAdmin_AutoVerified() {
        PendingRegistration pending = new PendingRegistration(
                "admin@gmail.com", "encoded", "Admin User", User.Role.ADMIN, "123456", LocalDateTime.now().plusMinutes(5));
        when(pendingRegistrationRepository.findById("admin@gmail.com")).thenReturn(Optional.of(pending));
        when(userRepository.countByRoleAndIsVerifiedTrue(User.Role.ADMIN)).thenReturn(0L);

        boolean verified = authService.verifyOTP("admin@gmail.com", "123456", OTP.Purpose.REGISTRATION);

        assertTrue(verified);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertTrue(userCaptor.getValue().getIsVerified());
        assertEquals(User.Role.ADMIN, userCaptor.getValue().getRole());
    }

    @Test
    void verifyOTP_Registration_SubsequentAdmin_PendingApproval() {
        PendingRegistration pending = new PendingRegistration(
                "admin2@gmail.com", "encoded", "Second Admin", User.Role.ADMIN, "123456", LocalDateTime.now().plusMinutes(5));
        when(pendingRegistrationRepository.findById("admin2@gmail.com")).thenReturn(Optional.of(pending));
        when(userRepository.countByRoleAndIsVerifiedTrue(User.Role.ADMIN)).thenReturn(1L);

        boolean verified = authService.verifyOTP("admin2@gmail.com", "123456", OTP.Purpose.REGISTRATION);

        assertTrue(verified);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertFalse(userCaptor.getValue().getIsVerified());
    }

    @Test
    void verifyOTP_PasswordReset_ValidOtp_DeletesOtpAndReturnsTrue() {
        OTP otp = new OTP();
        otp.setUser(regularUser);
        otp.setOtpCode("999999");
        otp.setPurpose(OTP.Purpose.PASSWORD_RESET);
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(5));

        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(regularUser));
        when(otpRepository.findByUserAndOtpCodeAndExpiresAtAfter(eq(regularUser), eq("999999"), any(LocalDateTime.class)))
                .thenReturn(Optional.of(otp));

        boolean verified = authService.verifyOTP("user@gmail.com", "999999", OTP.Purpose.PASSWORD_RESET);

        assertTrue(verified);
        verify(otpRepository).delete(otp);
    }

    @Test
    void verifyOTP_PasswordReset_UserNotFound_ReturnsFalse() {
        when(userRepository.findByEmail("missing@gmail.com")).thenReturn(Optional.empty());

        assertFalse(authService.verifyOTP("missing@gmail.com", "999999", OTP.Purpose.PASSWORD_RESET));
    }

    @Test
    void initiatePasswordReset_VerifiedUser_SavesOtpAndSendsEmail() {
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(regularUser));

        boolean result = authService.initiatePasswordReset("user@gmail.com");

        assertTrue(result);
        verify(otpRepository).save(any(OTP.class));
        verify(emailService).sendOTPEmail(eq("user@gmail.com"), anyString(), eq(OTP.Purpose.PASSWORD_RESET));
    }

    @Test
    void initiatePasswordReset_UnverifiedOrMissingUser_ReturnsFalse() {
        regularUser.setIsVerified(false);
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(regularUser));
        when(userRepository.findByEmail("missing@gmail.com")).thenReturn(Optional.empty());

        assertFalse(authService.initiatePasswordReset("user@gmail.com"));
        assertFalse(authService.initiatePasswordReset("missing@gmail.com"));
        verifyNoInteractions(otpRepository);
    }

    @Test
    void resetPassword_ValidOtp_EncodesAndSavesNewPassword() {
        OTP otp = new OTP();
        otp.setUser(regularUser);
        otp.setOtpCode("111222");

        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(regularUser));
        when(otpRepository.findByUserAndOtpCodeAndExpiresAtAfter(eq(regularUser), eq("111222"), any(LocalDateTime.class)))
                .thenReturn(Optional.of(otp));
        when(passwordEncoder.encode("newPass123")).thenReturn("encodedNewPass");

        boolean result = authService.resetPassword("user@gmail.com", "111222", "newPass123");

        assertTrue(result);
        assertEquals("encodedNewPass", regularUser.getPassword());
        verify(userRepository).save(regularUser);
    }

    @Test
    void resetPassword_InvalidOtp_ReturnsFalse() {
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(regularUser));
        when(otpRepository.findByUserAndOtpCodeAndExpiresAtAfter(eq(regularUser), eq("000000"), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());

        boolean result = authService.resetPassword("user@gmail.com", "000000", "newPass123");

        assertFalse(result);
        verify(userRepository, never()).save(any());
    }

    @Test
    void generateOTP_ReturnsSixDigitNumericString() {
        String otp = authService.generateOTP();
        assertNotNull(otp);
        assertTrue(otp.matches("\\d{6}"));
    }

    @Test
    void pendingRegistrationHelpers_WorkAsExpected() {
        PendingRegistration pending = new PendingRegistration(
                "user@gmail.com", "encoded", "Test User", User.Role.USER, "111111", LocalDateTime.now().plusMinutes(5));
        when(pendingRegistrationRepository.findById("user@gmail.com")).thenReturn(Optional.of(pending));
        when(pendingRegistrationRepository.existsById("user@gmail.com")).thenReturn(true);

        assertTrue(authService.hasPendingRegistration("user@gmail.com"));
        assertTrue(authService.getPendingRegistration("user@gmail.com").isPresent());

        authService.updatePendingRegistrationOTP("user@gmail.com", "222222");
        assertEquals("222222", pending.getOtpCode());
        verify(pendingRegistrationRepository).save(pending);

        OTP otp = new OTP();
        otp.setUser(regularUser);
        authService.saveOTP(otp);
        verify(otpRepository).save(otp);

        authService.sendOTPEmail("user@gmail.com", "222222", OTP.Purpose.REGISTRATION);
        verify(emailService).sendOTPEmail("user@gmail.com", "222222", OTP.Purpose.REGISTRATION);
    }

    @Test
    void cleanupExpiredPendingRegistrations_DeletesExpiredEntries() {
        PendingRegistration expired = new PendingRegistration(
                "old@gmail.com", "encoded", "Old", User.Role.USER, "123456", LocalDateTime.now().minusMinutes(5));
        when(pendingRegistrationRepository.findByExpiresAtBefore(any(LocalDateTime.class)))
                .thenReturn(List.of(expired));

        authService.cleanupExpiredPendingRegistrations();

        verify(pendingRegistrationRepository).deleteAll(List.of(expired));
    }

    @Test
    void cleanupExpiredPendingRegistrations_NoExpired_DoesNotDelete() {
        when(pendingRegistrationRepository.findByExpiresAtBefore(any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());

        authService.cleanupExpiredPendingRegistrations();

        verify(pendingRegistrationRepository, never()).deleteAll(any());
    }
}
