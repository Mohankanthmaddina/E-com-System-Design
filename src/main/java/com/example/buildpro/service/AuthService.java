package com.example.buildpro.service;

import com.example.buildpro.model.User;
import com.example.buildpro.model.OTP;
import com.example.buildpro.repository.PendingRegistrationRepository;
import com.example.buildpro.repository.UserRepository;
import com.example.buildpro.repository.OTPRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import java.util.regex.Pattern;
import org.springframework.scheduling.annotation.Scheduled;

@Slf4j
@Service
public class AuthService {

    private final UserRepository userRepository;

    private final OTPRepository otpRepository;

    private final com.example.buildpro.repository.PendingRegistrationRepository pendingRegistrationRepository;

    private final EmailService emailService;

    private final PasswordEncoder passwordEncoder;

    // SecureRandom for better security
    private final java.security.SecureRandom secureRandom = new java.security.SecureRandom();

    // Inner class Removed - using Entity
    // com.example.buildpro.model.PendingRegistration

    /**
     * Strict email format validation
     */
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public AuthService(UserRepository userRepository, OTPRepository otpRepository, PendingRegistrationRepository pendingRegistrationRepository, EmailService emailService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.pendingRegistrationRepository = pendingRegistrationRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    private boolean isValidEmailFormat(String email) {
        return email != null && EMAIL_PATTERN.matcher(email).matches();
    }

    /**
     * Store registration data in database and send OTP
     * User is NOT saved to user table until OTP verification
     */
    @Transactional
    public com.example.buildpro.model.PendingRegistration registerUser(User user) {
        // Basic email format validation
        if (!isValidEmailFormat(user.getEmail())) {
            log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService400", user.getEmail(), "Invalid_Email_Format");
            throw new IllegalArgumentException("Invalid email format: " + user.getEmail());
        }

        // Generate OTP
        String otpCode = generateOTP();

        // Encode password
        String encodedPassword = passwordEncoder.encode(user.getPassword());

        // Create pending registration entity
        com.example.buildpro.model.PendingRegistration pendingData = new com.example.buildpro.model.PendingRegistration(
                user.getEmail(),
                encodedPassword,
                user.getName(),
                user.getRole(),
                otpCode,
                LocalDateTime.now().plusMinutes(10));

        // Save to DB (upsert)
        pendingRegistrationRepository.save(pendingData);

        log.info("Log_ID: {}, Email : {}, message: {}", "AuthService201", user.getEmail(), "Pending_Registration_Created_Role_" + user.getRole());

        // Send OTP email
        emailService.sendOTPEmail(user.getEmail(), otpCode, OTP.Purpose.REGISTRATION);

        return pendingData;
    }

    @Transactional
    public boolean verifyOTP(String email, String otpCode, OTP.Purpose purpose) {
        if (purpose == OTP.Purpose.REGISTRATION) {
            // For registration, check DB storage
            Optional<com.example.buildpro.model.PendingRegistration> pendingDataOpt = pendingRegistrationRepository
                    .findById(email);

            if (pendingDataOpt.isEmpty()) {
                log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService404", email, "No_Pending_Registration_Found");
                return false;
            }

            com.example.buildpro.model.PendingRegistration pendingData = pendingDataOpt.get();

            // Check if OTP matches
            if (!pendingData.getOtpCode().equals(otpCode)) {
                log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService401", email, "Invalid_Registration_OTP");
                return false;
            }

            // Check if OTP is expired
            if (pendingData.getExpiresAt().isBefore(LocalDateTime.now())) {
                log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService401", email, "Registration_OTP_Expired");
                pendingRegistrationRepository.delete(pendingData); // Clean up expired data
                return false;
            }

            // OTP is valid - Create the actual user now
            User newUser = new User();
            newUser.setEmail(pendingData.getEmail());
            newUser.setPassword(pendingData.getEncodedPassword()); // Already encoded
            newUser.setName(pendingData.getName());
            newUser.setRole(pendingData.getRole());

            // SECURITY FEATURE: First admin auto-verified, subsequent admins need approval
            if (pendingData.getRole() == User.Role.ADMIN) {
                long verifiedAdminCount = userRepository.countByRoleAndIsVerifiedTrue(User.Role.ADMIN);

                if (verifiedAdminCount == 0) {
                    // First admin - auto-verify
                    newUser.setIsVerified(true);
                    log.info("Log_ID: {}, Email : {}, message: {}", "AuthService201", email, "First_Admin_Account_Created_Auto_Verified");
                } else {
                    // Subsequent admin - needs approval
                    newUser.setIsVerified(false);
                    log.info("Log_ID: {}, Email : {}, message: {}", "AuthService201", email, "Admin_Account_Created_Pending_Approval");
                }
            } else {
                // Regular user - auto-verify after OTP
                newUser.setIsVerified(true);
                log.info("Log_ID: {}, Email : {}, message: {}", "AuthService201", email, "User_Account_Created_Verified");
            }

            // Save the user to database
            userRepository.save(newUser);

            // Remove from pending storage
            pendingRegistrationRepository.delete(pendingData);
            log.info("Log_ID: {}, Email : {}, message: {}", "AuthService200", email, "Pending_Registration_Removed");

            return true;

        } else if (purpose == OTP.Purpose.PASSWORD_RESET) {
            // For password reset, check User table with OTP table
            Optional<User> userOpt = userRepository.findByEmail(email);
            if (userOpt.isEmpty()) {
                log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AuthService404", email, "Suspicious_User");
                return false;
            }

            User user = userOpt.get();
            Optional<OTP> otpOpt = otpRepository.findByUserAndOtpCodeAndExpiresAtAfter(
                    user, otpCode, LocalDateTime.now());

            if (otpOpt.isPresent()) {
                log.info("Log_ID: {}, Email : {}, message: {}", "AuthService200", email, "Password_Reset_OTP_Verified");
                otpRepository.delete(otpOpt.get());
                return true;
            }
            log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService401", email, "Invalid_Or_Expired_Password_Reset_OTP");
        }

        return false;
    }

    public boolean initiatePasswordReset(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AuthService404", email, "Suspicious_User");
            return false;
        }

        User user = userOpt.get();
        if (!user.getIsVerified()) {
            log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService403", email, "User_Not_Verified_For_Password_Reset");
            return false;
        }
        String otpCode = generateOTP();

        OTP otp = new OTP();
        otp.setUser(user);
        otp.setOtpCode(otpCode);
        otp.setPurpose(OTP.Purpose.PASSWORD_RESET);
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        otpRepository.save(otp);

        emailService.sendOTPEmail(email, otpCode, OTP.Purpose.PASSWORD_RESET);
        log.info("Log_ID: {}, Email : {}, message: {}", "AuthService200", email, "Password_Reset_Initiated");
        return true;
    }

    public boolean resetPassword(String email, String otpCode, String newPassword) {
        boolean otpVerified = verifyOTP(email, otpCode, OTP.Purpose.PASSWORD_RESET);

        if (otpVerified) {
            Optional<User> userOpt = userRepository.findByEmail(email);

            if (userOpt.isPresent()) {
                User user = userOpt.get();
                user.setPassword(passwordEncoder.encode(newPassword));
                userRepository.save(user);
                log.info("Log_ID: {}, Email : {}, message: {}", "AuthService200", email, "Password_Updated_Successfully");
                return true;
            }
            log.warn("Log_ID: {}, User Not Found : {}, message: {}", "AuthService404", email, "Suspicious_User");
        } else {
            log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService401", email, "Password_Reset_OTP_Verification_Failed");
        }
        return false;
    }

    public String generateOTP() {
        return String.valueOf(100000 + secureRandom.nextInt(900000));
    }

    /**
     * Save OTP to database
     */
    public void saveOTP(OTP otp) {
        otpRepository.save(otp);
        log.info("Log_ID: {}, User : {}, message: {}", "AuthService201", otp.getUser() != null ? otp.getUser().getId() : null, "OTP_Saved");
    }

    /**
     * Send OTP email
     */
    public void sendOTPEmail(String email, String otpCode, OTP.Purpose purpose) {
        emailService.sendOTPEmail(email, otpCode, purpose);
    }

    /**
     * Get pending registration by email
     */
    public Optional<com.example.buildpro.model.PendingRegistration> getPendingRegistration(String email) {
        return pendingRegistrationRepository.findById(email);
    }

    /**
     * Update pending registration OTP
     */
    @Transactional
    public void updatePendingRegistrationOTP(String email, String newOtpCode) {
        Optional<com.example.buildpro.model.PendingRegistration> dataOpt = pendingRegistrationRepository
                .findById(email);
        if (dataOpt.isPresent()) {
            com.example.buildpro.model.PendingRegistration data = dataOpt.get();
            data.setOtpCode(newOtpCode);
            data.setExpiresAt(LocalDateTime.now().plusMinutes(10));
            pendingRegistrationRepository.save(data);
            log.info("Log_ID: {}, Email : {}, message: {}", "AuthService200", email, "Pending_Registration_OTP_Updated");
        } else {
            log.warn("Log_ID: {}, Email : {}, message: {}", "AuthService404", email, "Pending_Registration_Not_Found_For_OTP_Update");
        }
    }

    /**
     * Check if there's a pending registration for email
     */
    public boolean hasPendingRegistration(String email) {
        return pendingRegistrationRepository.existsById(email);
    }

    /**
     * Clean up expired pending registrations (runs every 10 minutes)
     */
    @Scheduled(fixedRate = 600000)
    public void cleanupExpiredPendingRegistrations() {
        LocalDateTime now = LocalDateTime.now();
        List<com.example.buildpro.model.PendingRegistration> expired = pendingRegistrationRepository
                .findByExpiresAtBefore(now);
        if (!expired.isEmpty()) {
            pendingRegistrationRepository.deleteAll(expired);
            log.info("Log_ID: {}, Count : {}, message: {}", "AuthService200", expired.size(), "Cleaned_Up_Expired_Pending_Registrations");
        }
    }
}
