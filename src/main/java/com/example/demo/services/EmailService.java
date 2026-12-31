package com.example.demo.services;

import com.example.demo.exceptions.InternalServiceException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final Logger log = LoggerFactory.getLogger(EmailService.class);

    @Value("${app.mail.from:${spring.mail.username:}}")
    private String fromEmail;

    @Autowired
    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    EmailService(JavaMailSender mailSender, String fromEmail) {
        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
    }

    @Async
    public void sendVerificationCode(UUID userId, String newEmail, String code) {
        String html = "<html>" +
                "<body>" +
                "<h3>Alteração de E-mail</h3>" +
                "<p>Você solicitou a alteração do seu e-mail no StudyFlow.</p>" +
                "<p>Seu código de verificação é: <b>" + code + "</b></p>" +
                "<p>Este código expira em 10 minutos.</p>" +
                "<p>Se você não solicitou esta alteração, ignore este e-mail.</p>" +
                "</body>" +
                "</html>";

        sendEmail(newEmail, "Código de verificação - StudyFlow", html);
        log.info("Código de verificação enviado para: {}", newEmail);
    }

    @Async
    public void sendTwoFactorCode(String email, String code) {
        String html = "<html>" +
                "<body style=\"font-family: sans-serif; color: #333;\">" +
                "<div style=\"max-width: 600px; margin: 0 auto; border: 1px solid #eee; padding: 20px; border-radius: 10px;\">" +
                "<h2 style=\"color: #FF7518; text-align: center;\">Autenticação de Dois Fatores</h2>" +
                "<p>Olá,</p>" +
                "<p>Você está tentando realizar login no <b>StudyFlow</b>. Para sua segurança, utilize o código abaixo para concluir a autenticação:</p>" +
                "<div style=\"text-align: center; margin: 30px 0; padding: 15px; background: #f9f9f9; border-radius: 8px; border: 1px dashed #FF7518;\">" +
                "<span style=\"font-size: 32px; font-weight: bold; letter-spacing: 5px; color: #333;\">" + code + "</span>" +
                "</div>" +
                "<p style=\"font-size: 14px; color: #666;\">Este código expira em <b>5 minutos</b> e é de uso único.</p>" +
                "<hr style=\"border: 0; border-top: 1px solid #eee; margin: 20px 0;\">" +
                "<p style=\"font-size: 12px; color: #999; text-align: center;\">Se você não reconhece esta tentativa de login, recomendamos alterar sua senha imediatamente.</p>" +
                "</div>" +
                "</body>" +
                "</html>";

        sendEmail(email, "Código de segurança (2FA) - StudyFlow", html);
        log.info("Código 2FA enviado para: {}", email);
    }

    @Async
    public void sendRegistrationCode(String email, String code) {
        String html = "<html>" +
                "<body style=\"font-family: sans-serif; color: #333;\">" +
                "<div style=\"max-width: 600px; margin: 0 auto; border: 1px solid #eee; padding: 20px; border-radius: 10px;\">" +
                "<h2 style=\"color: #FF7518; text-align: center;\">Confirmação de E-mail</h2>" +
                "<p>Olá,</p>" +
                "<p>Obrigado por se cadastrar no <b>StudyFlow</b>. Utilize o código abaixo para confirmar seu e-mail e finalizar o cadastro:</p>" +
                "<div style=\"text-align: center; margin: 30px 0; padding: 15px; background: #f9f9f9; border-radius: 8px; border: 1px dashed #FF7518;\">" +
                "<span style=\"font-size: 32px; font-weight: bold; letter-spacing: 5px; color: #333;\">" + code + "</span>" +
                "</div>" +
                "<p style=\"font-size: 14px; color: #666;\">Este código expira em <b>10 minutos</b> e é de uso único.</p>" +
                "<hr style=\"border: 0; border-top: 1px solid #eee; margin: 20px 0;\">" +
                "<p style=\"font-size: 12px; color: #999; text-align: center;\">Se você não solicitou este cadastro, ignore este e-mail.</p>" +
                "</div>" +
                "</body>" +
                "</html>";

        sendEmail(email, "Confirme seu e-mail - StudyFlow", html);
        log.info("Código de confirmação de cadastro enviado para: {}", email);
    }

    @Async
    public void sendDisableTwoFactorCode(String email, String code) {
        String html = "<html>" +
                "<body style=\"font-family: sans-serif; color: #333;\">" +
                "<div style=\"max-width: 600px; margin: 0 auto; border: 1px solid #eee; padding: 20px; border-radius: 10px;\">" +
                "<h2 style=\"color: #FF7518; text-align: center;\">Desativação do 2FA</h2>" +
                "<p>Olá,</p>" +
                "<p>Você solicitou a desativação da autenticação de dois fatores (2FA) na sua conta do <b>StudyFlow</b>. Utilize o código abaixo para confirmar:</p>" +
                "<div style=\"text-align: center; margin: 30px 0; padding: 15px; background: #f9f9f9; border-radius: 8px; border: 1px dashed #FF7518;\">" +
                "<span style=\"font-size: 32px; font-weight: bold; letter-spacing: 5px; color: #333;\">" + code + "</span>" +
                "</div>" +
                "<p style=\"font-size: 14px; color: #666;\">Este código expira em <b>5 minutos</b> e é de uso único.</p>" +
                "<hr style=\"border: 0; border-top: 1px solid #eee; margin: 20px 0;\">" +
                "<p style=\"font-size: 12px; color: #999; text-align: center;\">Se você não solicitou esta alteração, ignore este e-mail e considere alterar sua senha.</p>" +
                "</div>" +
                "</body>" +
                "</html>";

        sendEmail(email, "Código para desativar 2FA - StudyFlow", html);
        log.info("Código de desativação 2FA enviado para: {}", email);
    }

    @Async
    public void sendPasswordResetLink(String email, String resetLink) {
        String html = "<html>" +
                "<body style=\"font-family: sans-serif; color: #333;\">" +
                "<div style=\"max-width: 600px; margin: 0 auto; border: 1px solid #eee; padding: 20px; border-radius: 10px;\">" +
                "<h2 style=\"color: #FF7518; text-align: center;\">Redefinição de Senha</h2>" +
                "<p>Olá,</p>" +
                "<p>Recebemos uma solicitação para redefinir a senha da sua conta no <b>StudyFlow</b>.</p>" +
                "<div style=\"text-align: center; margin: 30px 0;\">" +
                "<a href=\"" + resetLink + "\" style=\"display: inline-block; padding: 12px 24px; background-color: #FF7518; color: #ffffff; text-decoration: none; font-weight: bold; border-radius: 8px;\">Redefinir senha</a>" +
                "</div>" +
                "<p style=\"font-size: 13px; color: #666;\">Se o botão não funcionar, copie e cole este link no navegador:</p>" +
                "<p style=\"font-size: 12px; color: #555; word-break: break-all;\">" + resetLink + "</p>" +
                "<p style=\"font-size: 14px; color: #666;\">Este link expira em <b>15 minutos</b> e é de uso único.</p>" +
                "<hr style=\"border: 0; border-top: 1px solid #eee; margin: 20px 0;\">" +
                "<p style=\"font-size: 12px; color: #999; text-align: center;\">Se você não solicitou a redefinição de senha, ignore este e-mail.</p>" +
                "</div>" +
                "</body>" +
                "</html>";

        sendEmail(email, "Redefinição de senha - StudyFlow", html);
        log.info("Link de redefinição de senha enviado para: {}", email);
    }

    private void sendEmail(String to, String subject, String html) {
        log.info("Tentando enviar e-mail para: {} | Assunto: {}", to, subject);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            if (fromEmail != null && !fromEmail.isBlank()) {
                helper.setFrom(fromEmail);
            }
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("E-mail enviado com sucesso para: {}", to);
        } catch (MessagingException | MailException e) {
            log.error("ERRO CRÍTICO no envio de e-mail para {}: {} | Causa: {}", 
                to, e.getMessage(), e.getCause() != null ? e.getCause().getMessage() : "Desconhecida");
            // Não relançamos InternalServiceException aqui pois o método é @Async
            // e o controller já respondeu ao usuário. O erro deve ser tratado pelo log.
        }
    }
}
