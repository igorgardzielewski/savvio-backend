package com.savvio.savvio.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.email.from}")
    private String fromEmail;

    public void sendVerificationEmail(String toEmail, String verificationCode) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("Verify your Savvio account");
            message.setText(buildVerificationEmailText(verificationCode));

            mailSender.send(message);

            System.out.println("✅ Verification email sent to: " + toEmail);
        } catch (Exception e) {
            System.err.println("❌ Failed to send email: " + e.getMessage());
            throw new RuntimeException("Failed to send verification email", e);
        }
    }

    private String buildVerificationEmailText(String verificationCode) {
        return """
                Welcome to Savvio!
                
                Your verification code is: %s
                
                This code will expire in 15 minutes.
                
                If you didn't request this code, please ignore this email.
                
                Note: You can request a new code after 5 minutes if needed.
                
                Best regards,
                The Savvio Team
                """.formatted(verificationCode);
    }
}

