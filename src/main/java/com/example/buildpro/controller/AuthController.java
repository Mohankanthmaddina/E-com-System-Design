package com.example.buildpro.controller;

import com.example.buildpro.model.OTP;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import com.example.buildpro.model.User;
import com.example.buildpro.service.AuthService;
import com.example.buildpro.dto.LoginRequest;
import com.example.buildpro.dto.RegisterRequest;
import com.example.buildpro.dto.OTPRequest;
import com.example.buildpro.service.UserService;

//import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import com.example.buildpro.util.JwtUtil;
import com.example.buildpro.dto.AuthResponse;

import java.util.HashMap;
import java.util.Map;
import com.example.buildpro.dto.UserSummaryDTO;
import java.util.Optional;
import com.example.buildpro.model.RefreshToken;
import com.example.buildpro.service.RefreshTokenService;
import jakarta.servlet.http.Cookie;
import org.springframework.http.HttpStatus;

//loggers
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
public class AuthController {

    public AuthController(AuthService authService, UserService userService, JwtUtil jwtUtil, AuthenticationManager authenticationManager, RefreshTokenService refreshTokenService) {
        this.authService = authService;
        this.userService = userService;
        this.jwtUtil = jwtUtil;
        this.authenticationManager = authenticationManager;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     - Basic email format validation (fallback)
     */
    private boolean isValidEmailFormat(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        String lowerEmail = email.toLowerCase().trim();
        String regex = "^[a-zA-Z0-9._%+-]+@(gmail\\.com|yahoo\\.com|outlook\\.com|hotmail\\.com)$";
        return lowerEmail.matches(regex);
    }

    private final AuthService authService;

    private final UserService userService;

    private final JwtUtil jwtUtil;

    private final AuthenticationManager authenticationManager;

    private final RefreshTokenService refreshTokenService;

    @PostMapping("/login")
    @ResponseBody
    public ResponseEntity<?> login(@RequestBody LoginRequest request,
                                   jakarta.servlet.http.HttpServletRequest httpRequest,
                                   jakarta.servlet.http.HttpServletResponse response) {
        log.info("Message : {}, Log_id : {}", "Inside Login Page", "Login0001");
        // Step 1: Authenticate credentials
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        } catch (Exception e) {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Invalid email or password", request.getEmail(), "Login0002");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Invalid email or password",
                    "message", "Please check your credentials and try again",
                    "type", "invalid_credentials"));
        }

        // Step 2: Load user safely
        Optional<User> userOpt = userService.findByEmail(request.getEmail());
        if (userOpt.isEmpty()) {
            log.warn("Message : {} | Email : {}, Log_id : {}", "User not found during login", request.getEmail(), "Login0003");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "User not found",
                    "message", "No account found with this email address",
                    "type", "invalid_credentials"));
        }
        User user = userOpt.get();

        // Step 3: Check verification status
        if (!user.getIsVerified()) {
            if (user.getRole() == User.Role.ADMIN) {
                log.warn("Message : {} | User_id : {}, Log_id : {}", "Admin account pending approval", user.getId(), "Login0004");
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Admin account pending approval",
                        "message",
                        "Your admin account is awaiting verification by an existing administrator. Please contact support.",
                        "type", "admin_pending"));
            } else {
                log.warn("Message : {} | User_id : {}, Log_id : {}", "User account not verified", user.getId(), "Login0005");
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Account not verified",
                        "message", "Please verify your email address to activate your account",
                        "type", "user_pending"));
            }
        }

        // Step 4: Check role matches login type selection
        String requestedRole = request.getRole();
        if (requestedRole == null || !requestedRole.equalsIgnoreCase(user.getRole().name())) {
            log.warn("Message : {} | User_id : {} | RequestedRole : {}, Log_id : {}", "Role mismatch during login", user.getId(), requestedRole, "Login0006");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Role mismatch",
                    "message", "Please select the correct login type (User or Admin)",
                    "type", "role_mismatch"));
        }

        // Step 5: Generate tokens — wrap in try-catch to surface any DB/runtime errors
        try {
            final String jwt = jwtUtil.generateToken(user.getId(), user.getRole().name());
            RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());

            String redirectUrl = (user.getRole() == User.Role.ADMIN) ? "/admin/dashboard" : "/homepage";

            Cookie refreshCookie = new Cookie("refreshToken", refreshToken.getToken());
            refreshCookie.setHttpOnly(true);
            refreshCookie.setPath("/");
            refreshCookie.setMaxAge(7 * 24 * 60 * 60);
            refreshCookie.setSecure(httpRequest.isSecure());
            response.addCookie(refreshCookie);

            Cookie jwtCookie = new Cookie("authToken", jwt);
            jwtCookie.setHttpOnly(true);
            jwtCookie.setPath("/");
            jwtCookie.setMaxAge(15 * 60);
            jwtCookie.setSecure(httpRequest.isSecure());
            response.addCookie(jwtCookie);

            log.info("Message : {} | User_id : {} | Role : {}, Log_id : {}", "Login successful", user.getId(), user.getRole().name(), "Login0007");
            return ResponseEntity.ok(new AuthResponse(jwt, "Login successful",
                    new UserSummaryDTO(user.getId(), user.getName(), user.getRole().name()), redirectUrl));

        } catch (Exception e) {
            log.error("Message : {} | User_id : {} | Error : {}, Log_id : {}", "Login failed due to server error", user.getId(), e.getMessage(), "Login0008", e);
            return ResponseEntity.status(500).body(Map.of(
                    "error", "Login failed due to server error",
                    "message", e.getMessage() != null ? e.getMessage() : "Internal server error",
                    "type", "server_error"));
        }
    }

    @PostMapping("/refresh-token")
    @ResponseBody
    public ResponseEntity<?> refreshToken(jakarta.servlet.http.HttpServletRequest request,
                                          jakarta.servlet.http.HttpServletResponse response) {
        log.info("Message : {}, Log_id : {}", "Inside Refresh Token Endpoint", "Refresh0001");
        String refreshToken = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("refreshToken".equals(cookie.getName())) {
                    refreshToken = cookie.getValue();
                    break;
                }
            }
        }

        if (refreshToken == null) {
            log.warn("Message : {}, Log_id : {}", "Refresh Token is missing in cookies", "Refresh0002");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Refresh Token is missing!"));
        }

        final String token = refreshToken;

        return refreshTokenService.findByToken(token)
                .map(refreshTokenService::verifyExpiration)
                .map(RefreshToken::getUser)
                .map(user -> {
                    String newJwt = jwtUtil.generateToken(user.getId(), user.getRole().name());

                    // Update authToken cookie
                    Cookie jwtCookie = new Cookie("authToken", newJwt);
                    jwtCookie.setHttpOnly(true);
                    jwtCookie.setPath("/");
                    jwtCookie.setMaxAge(15 * 60); // 15 minutes
                    jwtCookie.setSecure(request.isSecure());
                    response.addCookie(jwtCookie);

                    log.info("Message : {} | User_id : {}, Log_id : {}", "Access token refreshed successfully", user.getId(), "Refresh0003");
                    return ResponseEntity.ok(Map.of(
                            "accessToken", newJwt,
                            "refreshToken", token));
                })
                .orElseThrow(() -> {
                    log.error("Message : {}, Log_id : {}", "Refresh token is not in database", "Refresh0004");
                    return new RuntimeException("Refresh token is not in database!");
                });
    }

    @PostMapping("/forgot-password")
    @ResponseBody
    public ResponseEntity<?> forgotPassword(@RequestParam String email) {
        log.info("Message : {} | Email : {}, Log_id : {}", "Forgot password requested", email, "ForgotPwd0001");
        boolean sent = authService.initiatePasswordReset(email);
        if (sent) {
            log.info("Message : {} | Email : {}, Log_id : {}", "Password reset OTP sent", email, "ForgotPwd0002");
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("email", email);
            response.put("type", "reset");
            return ResponseEntity.ok(response);
        } else {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Forgot password failed - Email not found or not verified", email, "ForgotPwd0003");
            return ResponseEntity.badRequest().body(Map.of("error", "Email not found or not verified"));
        }
    }

    @PostMapping("/reset-password")
    @ResponseBody
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        String otpCode = request.get("otpCode");
        String newPassword = request.get("newPassword");
        log.info("Message : {} | Email : {}, Log_id : {}", "Reset password requested", email, "ResetPwd0001");

        boolean success = authService.resetPassword(email, otpCode, newPassword);
        if (success) {
            log.info("Message : {} | Email : {}, Log_id : {}", "Password reset successful", email, "ResetPwd0002");
            return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Password reset successful"));
        } else {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Password reset failed - Invalid OTP or email", email, "ResetPwd0003");
            return ResponseEntity.badRequest().body(Map.of("status", "FAIL", "message", "Invalid OTP or email"));
        }
    }

    @PostMapping("/verify-otp")
    @ResponseBody
    public ResponseEntity<?> verifyOTP(@RequestBody OTPRequest request) {
        log.info("Message : {} | Email : {} | Purpose : {}, Log_id : {}", "Verify OTP requested", request.getEmail(), request.getPurpose(), "VerifyOTP0001");
        boolean isValid = authService.verifyOTP(request.getEmail(), request.getOtpCode(), request.getPurpose());
        if (isValid) {
            log.info("Message : {} | Email : {}, Log_id : {}", "OTP verified successfully", request.getEmail(), "VerifyOTP0002");
            return ResponseEntity.ok("OTP verified successfully");
        } else {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Invalid or expired OTP", request.getEmail(), "VerifyOTP0003");
            return ResponseEntity.badRequest().body("Invalid or expired OTP");
        }
    }

    @PostMapping("/register")
    @ResponseBody
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        log.info("Message : {} | Email : {}, Log_id : {}", "Inside Register Endpoint", request.getEmail(), "Register0001");
        // Check if email already exists in verified users table
        if (userService.existsByEmail(request.getEmail())) {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Registration failed - Email already exists", request.getEmail(), "Register0002");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Email already exists",
                    "message",
                    "This email address is already registered. Please use a different email or try logging in.",
                    "type", "email_exists"));
        }

        // Basic email format validation
        if (!isValidEmailFormat(request.getEmail())) {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Registration failed - Invalid email format", request.getEmail(), "Register0003");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Invalid email format",
                    "message", "Please enter a valid email address format (e.g., user@example.com).",
                    "type", "email_invalid"));
        }

        // Create user setters
        User user = new User();
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword()); // Password will be encoded in AuthService
        user.setName(request.getName());

        // set role based on request
        try {
            user.setRole(User.Role.valueOf(request.getRole().toUpperCase())); // USER or ADMIN
        } catch (IllegalArgumentException e) {
            log.warn("Message : {} | Email : {} | Role : {}, Log_id : {}", "Registration failed - Invalid role provided", request.getEmail(), request.getRole(), "Register0004");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Invalid role provided",
                    "message", "Please select a valid role (USER or ADMIN)",
                    "type", "invalid_role"));
        }

        try {
            // Store registration data in database (pending state) and send OTP
            // User will be created ONLY after OTP verification
            com.example.buildpro.model.PendingRegistration pendingData = authService.registerUser(user);

            log.info("Message : {} | Email : {} | Role : {}, Log_id : {}", "OTP sent to email for registration", pendingData.getEmail(), pendingData.getRole().name(), "Register0005");
            return ResponseEntity.ok(Map.of(
                    "message", "OTP sent to email. Please verify to complete registration.",
                    "email", pendingData.getEmail(),
                    "role", pendingData.getRole().name(),
                    "success", true));
        } catch (IllegalArgumentException e) {
            log.warn("Message : {} | Email : {} | Error : {}, Log_id : {}", "Registration failed - Invalid argument", request.getEmail(), e.getMessage(), "Register0006");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Registration failed",
                    "message", e.getMessage(),
                    "type", "registration_error"));
        } catch (Exception e) {
            log.error("Message : {} | Email : {} | Error : {}, Log_id : {}", "Registration failed due to server error", request.getEmail(), e.getMessage(), "Register0007", e);
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Registration failed",
                    "message", "An error occurred during registration. Please try again.",
                    "type", "registration_error"));
        }
    }

    @PostMapping("/resend-otp-submit") // Changed URL to avoid conflict
    @ResponseBody
    public ResponseEntity<?> resendOTP(@RequestParam String email) {
        log.info("Message : {} | Email : {}, Log_id : {}", "Resend OTP requested", email, "ResendOTP0001");
        if (authService.hasPendingRegistration(email)) {
            java.util.Optional<com.example.buildpro.model.PendingRegistration> pendingOpt = authService
                    .getPendingRegistration(email);
            if (pendingOpt.isPresent()) {
                String newOtp = authService.generateOTP();
                authService.updatePendingRegistrationOTP(email, newOtp);
                authService.sendOTPEmail(email, newOtp, OTP.Purpose.REGISTRATION);
                log.info("Message : {} | Email : {}, Log_id : {}", "Resend OTP sent successfully", email, "ResendOTP0002");
                return ResponseEntity.ok(Map.of(
                        "success", true,
                        "message", "OTP sent successfully",
                        "email", email,
                        "role", pendingOpt.get().getRole().name()
                ));
            }
        }
        log.warn("Message : {} | Email : {}, Log_id : {}", "Resend OTP failed - No pending registration found", email, "ResendOTP0003");
        return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "error", "No pending registration found",
                "message", "No pending registration found for this email address"
        ));
    }

    @PostMapping("/registration-verification")
    @ResponseBody
    public ResponseEntity<?> registrationVerification(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        String otpCode = request.get("otp");
        log.info("Message : {} | Email : {}, Log_id : {}", "Registration verification requested", email, "RegVerify0001");

        if (email == null || email.isEmpty()) {
            log.warn("Message : {}, Log_id : {}", "Registration verification failed - Email is required", "RegVerify0002");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Email is required",
                    "message", "Please provide a valid email address",
                    "type", "email_required"));
        }

        if (otpCode == null || otpCode.isEmpty()) {
            log.warn("Message : {} | Email : {}, Log_id : {}", "Registration verification failed - OTP is required", email, "RegVerify0003");
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "OTP is required",
                    "message", "Please enter the verification code",
                    "type", "otp_required"));
        }

        try {
            boolean verified = authService.verifyOTP(email, otpCode, OTP.Purpose.REGISTRATION);

            if (verified) {
                log.info("Message : {} | Email : {}, Log_id : {}", "Account verified successfully", email, "RegVerify0004");
                return ResponseEntity.ok(Map.of(
                        "message", "Account verified successfully",
                        "success", true));
            } else {
                log.warn("Message : {} | Email : {}, Log_id : {}", "Registration verification failed - Invalid or expired OTP", email, "RegVerify0005");
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Invalid or expired OTP",
                        "message", "The verification code you entered is invalid or has expired. Please try again.",
                        "type", "invalid_otp"));
            }
        } catch (Exception e) {
            log.error("Message : {} | Email : {} | Error : {}, Log_id : {}", "Registration verification failed due to exception", email, e.getMessage(), "RegVerify0006", e);
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Verification failed",
                    "message", "An error occurred during verification. Please try again.",
                    "type", "verification_error"));
        }
    }

    @GetMapping("/api/auth/me")
    @ResponseBody
    public ResponseEntity<?> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            log.warn("Message : {}, Log_id : {}", "Unauthorized access to /api/auth/me", "AuthMe0001");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not authenticated"));
        }

        Object principal = authentication.getPrincipal();
        String identifier;
        if (principal instanceof UserDetails) {
            identifier = ((UserDetails) principal).getUsername(); // This is the ID in our CustomUserDetailsService
        } else {
            identifier = principal.toString();
        }

        try {
            Long userId = Long.parseLong(identifier);
            return userService.findById(userId)
                    .map(user -> {
                        log.info("Message : {} | User_id : {}, Log_id : {}", "Fetched current user profile", user.getId(), "AuthMe0002");
                        return ResponseEntity.ok(Map.of(
                                "id", user.getId(),
                                "name", user.getName(),
                                "email", user.getEmail(),
                                "role", user.getRole().name()));
                    })
                    .orElseGet(() -> {
                        log.warn("Message : {} | User_id : {}, Log_id : {}", "User not found in /api/auth/me", userId, "AuthMe0003");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "User not found"));
                    });
        } catch (NumberFormatException e) {
            // If identifier is not a Long(ID), it might be an email, let's try findByEmail
            return userService.findByEmail(identifier)
                    .map(user -> {
                        log.info("Message : {} | User_id : {}, Log_id : {}", "Fetched current user profile by email", user.getId(), "AuthMe0004");
                        return ResponseEntity.ok(Map.of(
                                "id", user.getId(),
                                "name", user.getName(),
                                "email", user.getEmail(),
                                "role", user.getRole().name()));
                    })
                    .orElseGet(() -> {
                        log.warn("Message : {} | Identifier : {}, Log_id : {}", "User not found by email in /api/auth/me", identifier, "AuthMe0005");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "User not found"));
                    });
        }
    }

    @PostMapping("/api/auth/logout")
    @ResponseBody
    public ResponseEntity<?> logout(jakarta.servlet.http.HttpServletRequest request,
                                    jakarta.servlet.http.HttpServletResponse response) {
        log.info("Message : {}, Log_id : {}", "User logged out successfully", "Logout0001");
        Cookie jwtCookie = new Cookie("authToken", null);
        jwtCookie.setPath("/");
        jwtCookie.setHttpOnly(true);
        jwtCookie.setMaxAge(0);
        jwtCookie.setSecure(request.isSecure());
        response.addCookie(jwtCookie);

        Cookie refreshCookie = new Cookie("refreshToken", null);
        refreshCookie.setPath("/");
        refreshCookie.setHttpOnly(true);
        refreshCookie.setMaxAge(0);
        refreshCookie.setSecure(request.isSecure());
        response.addCookie(refreshCookie);

        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

}