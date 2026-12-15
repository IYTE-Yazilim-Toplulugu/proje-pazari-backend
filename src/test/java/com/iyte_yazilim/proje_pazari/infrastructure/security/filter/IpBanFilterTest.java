package com.iyte_yazilim.proje_pazari.infrastructure.security.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.iyte_yazilim.proje_pazari.application.services.BanCheckService;
import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class IpBanFilterTest {

    private static final String DIRECT = "203.0.113.9";
    private static final String CLIENT = "198.51.100.7";
    private static final String PROXY = "10.0.0.1";

    private static MockHttpServletRequest request(String remoteAddr, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    @DisplayName("Banned direct peer cannot bypass the ban with a spoofed X-Forwarded-For")
    void bannedDirectPeer_spoofedForwardedForDoesNotBypass() throws Exception {
        BanCheckService banCheckService = mock(BanCheckService.class);
        when(banCheckService.isIpBanned(DIRECT)).thenReturn(true);
        when(banCheckService.isIpBanned(CLIENT)).thenReturn(false);
        IpBanFilter filter = new IpBanFilter(banCheckService, new ClientIpResolver(""));

        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chained.set(true);
        filter.doFilter(request(DIRECT, CLIENT), response, chain);

        assertEquals(403, response.getStatus());
        assertFalse(chained.get());
    }

    @Test
    @DisplayName("Banned client behind a trusted proxy is blocked via X-Forwarded-For")
    void bannedClientBehindTrustedProxy_blocked() throws Exception {
        BanCheckService banCheckService = mock(BanCheckService.class);
        when(banCheckService.isIpBanned(CLIENT)).thenReturn(true);
        IpBanFilter filter = new IpBanFilter(banCheckService, new ClientIpResolver("10.0.0.0/8"));

        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chained.set(true);
        filter.doFilter(request(PROXY, CLIENT), response, chain);

        assertEquals(403, response.getStatus());
        assertFalse(chained.get());
    }

    @Test
    @DisplayName("Unbanned client behind a trusted proxy passes through")
    void unbannedClientBehindTrustedProxy_passes() throws Exception {
        BanCheckService banCheckService = mock(BanCheckService.class);
        IpBanFilter filter = new IpBanFilter(banCheckService, new ClientIpResolver("10.0.0.0/8"));

        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chained.set(true);
        filter.doFilter(request(PROXY, CLIENT), response, chain);

        assertEquals(200, response.getStatus());
        assertTrue(chained.get());
    }
}
