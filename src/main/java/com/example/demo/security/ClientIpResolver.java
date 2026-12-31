package com.example.demo.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Component
public class ClientIpResolver {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}$"
    );
    private static final Pattern IPV6_CHARS_PATTERN = Pattern.compile("^[0-9a-fA-F:]+$");

    private final List<IpAddressMatcher> trustedProxyMatchers;

    public ClientIpResolver(
            @Value("${app.rate-limit.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}") String trustedProxiesConfig) {
        this.trustedProxyMatchers = Arrays.stream(trustedProxiesConfig.split(","))
                .map(this::parseTrustedProxyMatcher)
                .filter(Objects::nonNull)
                .toList();
    }

    public String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = normalizeIpLiteral(request.getRemoteAddr());
        if (remoteAddr == null) {
            return "unknown";
        }

        // Only trust forwarding headers if the direct TCP peer is a configured trusted proxy.
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            String[] hops = forwardedFor.split(",");
            // Walk right-to-left so client-injected left-most headers cannot spoof the IP.
            for (int i = hops.length - 1; i >= 0; i--) {
                String candidate = normalizeIpLiteral(hops[i]);
                if (candidate != null && !isTrustedProxy(candidate)) {
                    return candidate;
                }
            }
        }

        String realIp = normalizeIpLiteral(request.getHeader("X-Real-IP"));
        if (realIp != null && !isTrustedProxy(realIp)) {
            return realIp;
        }

        return remoteAddr;
    }

    private boolean isTrustedProxy(String ip) {
        for (IpAddressMatcher matcher : trustedProxyMatchers) {
            if (matcher.matches(ip)) {
                return true;
            }
        }
        return false;
    }

    private IpAddressMatcher parseTrustedProxyMatcher(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        int slashIdx = trimmed.indexOf('/');
        if (slashIdx < 0) {
            String normalized = normalizeIpLiteral(trimmed);
            return normalized != null ? new IpAddressMatcher(normalized) : null;
        }

        String ipPart = trimmed.substring(0, slashIdx).trim();
        String prefixPart = trimmed.substring(slashIdx + 1).trim();
        InetAddress address = parseIpAddress(ipPart);
        if (address == null) {
            return null;
        }

        int prefix;
        try {
            prefix = Integer.parseInt(prefixPart);
        } catch (NumberFormatException e) {
            return null;
        }

        int maxPrefix = address instanceof Inet4Address ? 32 : 128;
        if (prefix < 0 || prefix > maxPrefix) {
            return null;
        }

        String hostAddress = address.getHostAddress();
        if ("0:0:0:0:0:0:0:1".equals(hostAddress) && prefix == 128) {
            return new IpAddressMatcher("127.0.0.1/32");
        }
        return new IpAddressMatcher(hostAddress + "/" + prefix);
    }

    private String normalizeIpLiteral(String raw) {
        InetAddress address = parseIpAddress(raw);
        if (address == null) {
            return null;
        }
        String hostAddress = address.getHostAddress();
        if ("0:0:0:0:0:0:0:1".equals(hostAddress)) {
            return "127.0.0.1";
        }
        return hostAddress;
    }

    private InetAddress parseIpAddress(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        // Strip optional IPv6 brackets and port if present, e.g. [::1]:8080
        if (trimmed.startsWith("[")) {
            int closeIdx = trimmed.indexOf(']');
            if (closeIdx > 1) {
                trimmed = trimmed.substring(1, closeIdx);
            }
        }

        // Strip IPv6 zone index if present (e.g. fe80::1%eth0)
        int zoneIdx = trimmed.indexOf('%');
        if (zoneIdx > 0) {
            trimmed = trimmed.substring(0, zoneIdx);
        }

        boolean isIpv4 = IPV4_PATTERN.matcher(trimmed).matches();
        boolean isIpv6 = !isIpv4 && trimmed.contains(":") && IPV6_CHARS_PATTERN.matcher(trimmed).matches();
        if (!isIpv4 && !isIpv6) {
            return null;
        }

        try {
            InetAddress address = InetAddress.getByName(trimmed);
            if (address instanceof Inet4Address || address instanceof Inet6Address) {
                return address;
            }
        } catch (Exception ignored) {
            return null;
        }

        return null;
    }
}
