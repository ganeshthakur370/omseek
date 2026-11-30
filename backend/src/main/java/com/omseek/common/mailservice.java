package com.omseek.common;

import com.omseek.config.omseekproperties;
import jakarta.mail.MessagingException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class mailservice {

    private final JavaMailSender mailSender;
    private final omseekproperties properties;

    public mailservice(JavaMailSender mailSender, omseekproperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    public void sendVerificationEmail(String to, String name, String verifyUrl) {
        if (mailSender == null || properties.getAdminSetupEmail() == null) {
            System.out.println("Mail not configured, skipping verification email to " + to);
            return;
        }

        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject("Verify your email - OMSeek");
            helper.setText(buildVerificationEmail(name, verifyUrl), true);
            mailSender.send(message);
        } catch (MessagingException e) {
            System.err.println("Failed to send verification email: " + e.getMessage());
        }
    }

    public void sendPasswordResetEmail(String to, String name, String resetUrl) {
        if (mailSender == null || properties.getAdminSetupEmail() == null) {
            System.out.println("Mail not configured, skipping password reset email to " + to);
            return;
        }

        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject("Reset your password - OMSeek");
            helper.setText(buildPasswordResetEmail(name, resetUrl), true);
            mailSender.send(message);
        } catch (MessagingException e) {
            System.err.println("Failed to send password reset email: " + e.getMessage());
        }
    }

    private String buildVerificationEmail(String name, String verifyUrl) {
        return """
            <html>
            <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;">
                <div style="text-align: center; margin-bottom: 30px;">
                    <h1 style="color: #1e3fd8; margin: 0;">OMSeek</h1>
                </div>
                <h2>Verify your email address</h2>
                <p>Hi %s,</p>
                <p>Thanks for signing up for OMSeek. Please click the button below to verify your email address:</p>
                <div style="text-align: center; margin: 30px 0;">
                    <a href="%s" style="background-color: #1e3fd8; color: white; padding: 14px 28px; text-decoration: none; border-radius: 6px; display: inline-block; font-weight: bold;">Verify Email</a>
                </div>
                <p>Or copy this link to your browser:</p>
                <p style="word-break: break-all; color: #666; font-size: 14px;">%s</p>
                <p>This link expires in 24 hours.</p>
                <hr style="border: none; border-top: 1px solid #eee; margin: 30px 0;">
                <p style="color: #999; font-size: 12px;">If you didn't create an account, you can safely ignore this email.</p>
            </body>
            </html>
            """.formatted(name, verifyUrl, verifyUrl);
    }

    private String buildPasswordResetEmail(String name, String resetUrl) {
        return """
            <html>
            <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;">
                <div style="text-align: center; margin-bottom: 30px;">
                    <h1 style="color: #1e3fd8; margin: 0;">OMSeek</h1>
                </div>
                <h2>Reset your password</h2>
                <p>Hi %s,</p>
                <p>You requested to reset your password. Click the button below to create a new password:</p>
                <div style="text-align: center; margin: 30px 0;">
                    <a href="%s" style="background-color: #1e3fd8; color: white; padding: 14px 28px; text-decoration: none; border-radius: 6px; display: inline-block; font-weight: bold;">Reset Password</a>
                </div>
                <p>Or copy this link to your browser:</p>
                <p style="word-break: break-all; color: #666; font-size: 14px;">%s</p>
                <p>This link expires in 1 hour.</p>
                <hr style="border: none; border-top: 1px solid #eee; margin: 30px 0;">
                <p style="color: #999; font-size: 12px;">If you didn't request this, you can safely ignore this email. Your password will not be changed.</p>
            </body>
            </html>
            """.formatted(name, resetUrl, resetUrl);
    }
}