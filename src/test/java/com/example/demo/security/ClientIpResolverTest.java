package com.example.demo.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver("127.0.0.1,::1,10.0.0.10");

    @Test
    void ignoresSpoofedHeadersWhenRemoteAddrIsNotTrustedProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.25");
        request.addHeader("X-Forwarded-For", "1.2.3.4");
        request.addHeader("X-Real-IP", "5.6.7.8");

        assertEquals("198.51.100.25", resolver.resolveClientIp(request));
    }

    @Test
    void picksRightmostUntrustedIpWhenBehindTrustedProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 203.0.113.50, 10.0.0.10");

        assertEquals("203.0.113.50", resolver.resolveClientIp(request));
    }

    @Test
    void ignoresMalformedForwardedForAndFallsBackToRealIp() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.10");
        request.addHeader("X-Forwarded-For", "not-an-ip, evil.host");
        request.addHeader("X-Real-IP", "203.0.113.77");

        assertEquals("203.0.113.77", resolver.resolveClientIp(request));
    }

    @Test
    void returnsUnknownWhenRemoteAddrIsInvalidOrMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("not-an-ip");

        assertEquals("unknown", resolver.resolveClientIp(request));
    }

    @Test
    void normalizesIpv6LoopbackAndHandlesBracketedIpv6WithPort() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("[::1]:8080");
        request.addHeader("X-Forwarded-For", "10.0.0.10");
        request.addHeader("X-Real-IP", "198.51.100.42");

        assertEquals("198.51.100.42", resolver.resolveClientIp(request));

        MockHttpServletRequest localOnly = new MockHttpServletRequest();
        localOnly.setRemoteAddr("0:0:0:0:0:0:0:1");
        assertEquals("127.0.0.1", resolver.resolveClientIp(localOnly));
    }

    @Test
    void trustsProxiesWithinConfiguredCidrRangesAndSkipsTrustedHops() {
        ClientIpResolver cidrResolver = new ClientIpResolver(
                "127.0.0.1,::1/128,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,100.64.0.0/10"
        );

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.24.15.8");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 198.51.100.77, 100.64.12.5");

        assertEquals("198.51.100.77", cidrResolver.resolveClientIp(request));
    }

    @Test
    void ignoresInvalidCidrEntriesWithoutBreakingValidOnes() {
        ClientIpResolver cidrResolver = new ClientIpResolver("invalid-ip,10.0.0.0/99,10.0.0.0/8");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Forwarded-For", "203.0.113.10");

        assertEquals("203.0.113.10", cidrResolver.resolveClientIp(request));
    }
}
