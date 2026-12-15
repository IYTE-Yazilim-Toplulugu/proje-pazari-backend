package com.iyte_yazilim.proje_pazari.infrastructure.security.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

    private static final String DIRECT = "203.0.113.9";
    private static final String CLIENT = "198.51.100.7";
    private static final String PROXY = "10.0.0.1";

    @SuppressWarnings("unchecked")
    private static ValueOperations<String, String> stubRedis(StringRedisTemplate redisTemplate) {
        ValueOperations<String, String> operations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(operations);
        when(operations.increment(anyString())).thenReturn(1L);
        return operations;
    }

    private static MockHttpServletRequest loginRequest(String remoteAddr, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/auth/login");
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    @DisplayName(
            "Spoofed X-Forwarded-For from an untrusted peer does not change the rate-limit key")
    void untrustedPeer_spoofedForwardedForIgnored() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> operations = stubRedis(redisTemplate);
        RateLimitFilter filter = new RateLimitFilter(redisTemplate, new ClientIpResolver(""));

        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chained.set(true);
        filter.doFilter(loginRequest(DIRECT, CLIENT), new MockHttpServletResponse(), chain);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(operations).increment(keyCaptor.capture());
        assertTrue(keyCaptor.getValue().endsWith(":" + DIRECT), keyCaptor.getValue());
        assertTrue(chained.get());
    }

    @Test
    @DisplayName("Client behind a trusted proxy is rate limited by the forwarded address")
    void trustedProxy_forwardedClientUsedAsKey() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> operations = stubRedis(redisTemplate);
        RateLimitFilter filter =
                new RateLimitFilter(redisTemplate, new ClientIpResolver("10.0.0.0/8"));

        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chained.set(true);
        filter.doFilter(loginRequest(PROXY, CLIENT), new MockHttpServletResponse(), chain);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(operations).increment(keyCaptor.capture());
        assertEquals("rate:LOGIN:" + CLIENT, keyCaptor.getValue());
        assertTrue(chained.get());
    }
}
