package com.example.demo.services;

import com.example.demo.exceptions.TooManyRequestsException;
import com.example.demo.security.ClientIpResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitServiceTest {

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService(new ClientIpResolver("127.0.0.1"));
    }

    @Test
    void registerBlocksByTargetEmailEvenIfIpRotates() {
        String email = "victim@example.com";

        for (int i = 1; i <= 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("198.51.100." + i);
            assertDoesNotThrow(() -> rateLimitService.checkAuthRegister(req, email));
        }

        MockHttpServletRequest fourthReq = new MockHttpServletRequest();
        fourthReq.setRemoteAddr("198.51.100.99");
        TooManyRequestsException exception = assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkAuthRegister(fourthReq, email));
        assertTrue(exception.getRetryAfterSeconds() > 0);
    }

    @Test
    void registerBlocksByIpEvenIfEmailChanges() {
        for (int i = 1; i <= 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("198.51.100.10");
            String email = "user" + i + "@example.com";
            assertDoesNotThrow(() -> rateLimitService.checkAuthRegister(req, email));
        }

        MockHttpServletRequest sixthReq = new MockHttpServletRequest();
        sixthReq.setRemoteAddr("198.51.100.10");
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkAuthRegister(sixthReq, "user6@example.com"));
    }

    @Test
    void emailChangeAndTwoFactorDisableBlockExcessiveRequests() {
        UUID userId = UUID.randomUUID();

        for (int i = 1; i <= 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("198.51.100." + i);
            assertDoesNotThrow(() -> rateLimitService.checkEmailChangeRequest(req, userId));
            assertDoesNotThrow(() -> rateLimitService.checkTwoFactorDisableRequest(req, userId));
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest();
        blockedReq.setRemoteAddr("198.51.100.50");
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkEmailChangeRequest(blockedReq, userId));
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkTwoFactorDisableRequest(blockedReq, userId));
    }

    @Test
    void loginTwoFactorForgotPasswordAndResetPasswordEnforceLimits() {
        String email = "User@Example.com";

        for (int i = 1; i <= 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("198.51.100." + i);
            assertDoesNotThrow(() -> rateLimitService.checkAuthLogin(req, email));
            assertDoesNotThrow(() -> rateLimitService.checkAuthTwoFactor(req, email));
            assertDoesNotThrow(() -> rateLimitService.checkAuthRegisterVerify(req, email));
        }

        MockHttpServletRequest blockedEmailReq = new MockHttpServletRequest();
        blockedEmailReq.setRemoteAddr("198.51.100.99");
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkAuthLogin(blockedEmailReq, "user@example.com"));
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkAuthTwoFactor(blockedEmailReq, "user@example.com"));
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkAuthRegisterVerify(blockedEmailReq, "user@example.com"));

        for (int i = 1; i <= 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("203.0.113." + i);
            assertDoesNotThrow(() -> rateLimitService.checkForgotPassword(req, email));
        }
        MockHttpServletRequest blockedForgot = new MockHttpServletRequest();
        blockedForgot.setRemoteAddr("203.0.113.99");
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkForgotPassword(blockedForgot, "user@example.com"));

        for (int i = 1; i <= 10; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("203.0.113.10");
            assertDoesNotThrow(() -> rateLimitService.checkResetPassword(req));
        }
        MockHttpServletRequest blockedReset = new MockHttpServletRequest();
        blockedReset.setRemoteAddr("203.0.113.10");
        assertThrows(TooManyRequestsException.class,
                () -> rateLimitService.checkResetPassword(blockedReset));
    }

    @Test
    void nullOrBlankEmailDoesNotThrowNullPointerException() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("198.51.100.123");
        assertDoesNotThrow(() -> rateLimitService.checkAuthLogin(req, null));
        assertDoesNotThrow(() -> rateLimitService.checkAuthRegister(req, "   "));
    }
}
