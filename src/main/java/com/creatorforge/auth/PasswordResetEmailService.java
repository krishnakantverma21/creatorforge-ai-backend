
package com.creatorforge.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetEmailService {

    private final JavaMailSender mailSender;
    private final String fromEmail;

    public PasswordResetEmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username}") String fromEmail
    ) {
        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
    }

    public void sendOtp(String email, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromEmail);
        message.setTo(email);
        message.setSubject("CreatorForge AI - Password Reset Code");

        message.setText(
                "Hello,\n\n"
                + "We received a request to reset your CreatorForge AI password.\n\n"
                + "Your password reset verification code is: " + otp + "\n\n"
                + "This code expires in 10 minutes.\n"
                + "You can request another code after 60 seconds.\n\n"
                + "If you did not request this password reset, "
                + "please ignore this email.\n\n"
                + "Regards,\nCreatorForge AI Team"
        );

        mailSender.send(message);
    }
}
