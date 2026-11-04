package com.vivekanand.placement;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class SmtpEmailService {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    public void sendPasswordResetOtp(String recipient, String otp, int expiryMinutes) {
        if (from.isBlank()) {
            throw new IllegalStateException("SMTP sender address is not configured");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject("Your Placement Cell password reset OTP");
        message.setText(
                "Your password reset OTP is: " + otp + "\n\n"
                        + "This code expires in " + expiryMinutes + " minutes and can be used once.\n"
                        + "If you did not request a password reset, you can ignore this email.");
        mailSender.send(message);
    }
}
