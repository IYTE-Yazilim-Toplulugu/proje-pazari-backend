package com.iyte_yazilim.proje_pazari.infrastructure.security.filter;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

/**
 * Resolves the client IP used for rate limiting and IP-ban checks.
 *
 * <p>{@code X-Forwarded-For} is only honoured when the immediate peer ({@code getRemoteAddr()}) is
 * a configured trusted proxy; the chain is then scanned right-to-left and the first untrusted
 * address is the client, since everything further left may have been spoofed by that client. In
 * every other case — including an empty trusted-proxy list — the remote address is used and
 * forwarding headers such as {@code X-Real-IP} are ignored.
 */
@Component
public class ClientIpResolver {

    private final List<IpAddressMatcher> trustedProxies;

    public ClientIpResolver(@Value("${app.security.trusted-proxies:}") String trustedProxies) {
        this.trustedProxies = parse(trustedProxies);
    }

    public String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddr;
        }

        String[] chain = forwardedFor.split(",");
        for (int i = chain.length - 1; i >= 0; i--) {
            String candidate = chain[i].trim();
            if (!candidate.isEmpty() && !isTrustedProxy(candidate)) {
                return candidate;
            }
        }
        for (String entry : chain) {
            String candidate = entry.trim();
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        return remoteAddr;
    }

    boolean isTrustedProxy(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        for (IpAddressMatcher trustedProxy : trustedProxies) {
            try {
                if (trustedProxy.matches(ip)) {
                    return true;
                }
            } catch (RuntimeException e) {
                // Unparseable addresses (e.g. "unknown" in the chain) are never trusted.
                return false;
            }
        }
        return false;
    }

    private static List<IpAddressMatcher> parse(String trustedProxies) {
        if (trustedProxies == null || trustedProxies.isBlank()) {
            return List.of();
        }
        return Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .map(IpAddressMatcher::new)
                .toList();
    }
}
