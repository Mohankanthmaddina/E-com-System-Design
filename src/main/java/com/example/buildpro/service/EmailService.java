package com.example.buildpro.service;

import com.example.buildpro.model.OTP;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async("emailTaskExecutor")
    public void sendOTPEmail(String toEmail, String otpCode, OTP.Purpose purpose) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(toEmail);
            message.setSubject(getEmailSubject(purpose));
            message.setText(getEmailContent(otpCode, purpose));
            message.setFrom("mohankanthmaddina1784@gmail.com");
            mailSender.send(message);
            log.info("Log_ID: {}, Email : {}, message: {}", "EmailService200", toEmail, "OTP_Email_Sent_Purpose_" + purpose);
        } catch (Exception e) {
            log.error("Log_ID: {}, Email : {}, message: {}", "EmailService500", toEmail, "OTP_Email_Send_Failed_" + e.getMessage(), e);
        }
    }

    private String getEmailSubject(OTP.Purpose purpose) {
        switch (purpose) {
            case REGISTRATION:
                return "Verify Your MegaMart Account";
            case PASSWORD_RESET:
                return "Reset Your MegaMart Password";
            default:
                return "MegaMart Notification";
        }
    }

    private String getEmailContent(String otpCode, OTP.Purpose purpose) {
        switch (purpose) {
            case REGISTRATION:
                return "Your OTP for MegaMart registration is: " + otpCode +
                        "\nThis OTP is valid for 10 minutes.";
            case PASSWORD_RESET:
                return "Your OTP for password reset is: " + otpCode +
                        "\nThis OTP is valid for 10 minutes.";
            default:
                return "Your OTP is: " + otpCode;
        }
    }

    @Async("emailTaskExecutor")
    public void sendEmail(String toEmail, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(toEmail);
            message.setSubject(subject);
            message.setText(body);
            message.setFrom("mohankanthmaddina1784@gmail.com");
            mailSender.send(message);
            log.info("Log_ID: {}, Email : {}, message: {}", "EmailService200", toEmail, "Email_Sent_Subject_" + subject);
        } catch (Exception e) {
            log.error("Log_ID: {}, Email : {}, message: {}", "EmailService500", toEmail, "Email_Send_Failed_" + e.getMessage(), e);
        }
    }
}
