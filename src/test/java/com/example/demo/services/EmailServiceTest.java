package com.example.demo.services;

import com.example.demo.exceptions.InternalServiceException;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private MimeMessage mimeMessage;
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        emailService = new EmailService(mailSender, "StudyFlow <noreply@test.local>");
    }

    @Test
    void sendVerificationCode_SendsMimeMessageWithCode() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendVerificationCode(UUID.randomUUID(), "novo@example.com", "123456");

        verify(mailSender).send(mimeMessage);
        assertEquals("StudyFlow <noreply@test.local>", mimeMessage.getFrom()[0].toString());
        assertEquals("novo@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Código de verificação - StudyFlow", mimeMessage.getSubject());
        assertTrue(mimeMessage.getContent().toString().contains("123456"));
    }

    @Test
    void sendTwoFactorCode_SendsMimeMessageWithCode() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendTwoFactorCode("user@example.com", "654321");

        verify(mailSender).send(mimeMessage);
        assertEquals("user@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Código de segurança (2FA) - StudyFlow", mimeMessage.getSubject());
        assertTrue(mimeMessage.getContent().toString().contains("654321"));
    }

    @Test
    void sendRegistrationCode_SendsMimeMessageWithCode() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendRegistrationCode("reg@example.com", "111222");

        verify(mailSender).send(mimeMessage);
        assertEquals("reg@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Confirme seu e-mail - StudyFlow", mimeMessage.getSubject());
        assertTrue(mimeMessage.getContent().toString().contains("111222"));
    }

    @Test
    void sendDisableTwoFactorCode_SendsMimeMessageWithCode() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendDisableTwoFactorCode("user@example.com", "999888");

        verify(mailSender).send(mimeMessage);
        assertEquals("user@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Código para desativar 2FA - StudyFlow", mimeMessage.getSubject());
        assertTrue(mimeMessage.getContent().toString().contains("999888"));
    }

    @Test
    void sendPasswordResetLink_SendsMimeMessageWithResetLink() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        String link = "https://app.studyflow.com/reset-password#token=abc123";

        emailService.sendPasswordResetLink("reset@example.com", link);

        verify(mailSender).send(mimeMessage);
        assertEquals("reset@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Redefinição de senha - StudyFlow", mimeMessage.getSubject());
        assertTrue(mimeMessage.getContent().toString().contains(link));
    }

    @Test
    void sendTwoFactorCode_WhenFromEmailIsBlank_StillSendsWithoutSettingFrom() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        EmailService serviceWithoutFrom = new EmailService(mailSender, "");

        serviceWithoutFrom.sendTwoFactorCode("user@example.com", "654321");

        verify(mailSender).send(mimeMessage);
        assertNull(mimeMessage.getFrom());
        assertEquals("user@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
    }

    @Test
    void sendTwoFactorCode_WhenMailExceptionOccurs_DoesNotThrowButLogs() {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP error")).when(mailSender).send(any(MimeMessage.class));

        // Como o envio agora é assíncrono e capturado por try-catch com log, 
        // a exceção não deve ser relançada.
        assertDoesNotThrow(() -> emailService.sendTwoFactorCode("user@example.com", "123456"));
    }

    @Test
    void sendTwoFactorCode_WhenMessagingExceptionOccurs_DoesNotThrowButLogs() throws Exception {
        MimeMessage failingMessage = mock(MimeMessage.class);
        when(mailSender.createMimeMessage()).thenReturn(failingMessage);
        doThrow(new MessagingException("Invalid address")).when(failingMessage).setSubject(anyString(), anyString());

        // Como o envio agora é assíncrono e capturado por try-catch com log, 
        // a exceção não deve ser relançada.
        assertDoesNotThrow(() -> emailService.sendTwoFactorCode("user@example.com", "123456"));
        verify(mailSender, never()).send(any(MimeMessage.class));
    }
}
