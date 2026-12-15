package com.iyte_yazilim.proje_pazari.infrastructure.security.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpResolverTest {

    private static final String DIRECT = "203.0.113.9";
    private static final String CLIENT = "198.51.100.7";
    private static final String PROXY_1 = "10.0.0.1";
    private static final String PROXY_2 = "10.0.0.2";
    private static final String PROXY_3 = "10.0.0.3";

    private static MockHttpServletRequest request(String remoteAddr, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    @DisplayName("Spoofed X-Forwarded-For from an untrusted peer is ignored")
    void untrustedPeer_spoofedForwardedForIgnored() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");

        assertEquals(DIRECT, resolver.resolveClientIp(request(DIRECT, CLIENT)));
    }

    @Test
    @DisplayName("Empty trusted-proxy list trusts no proxy")
    void emptyTrustedList_forwardedForIgnored() {
        assertEquals(PROXY_1, new ClientIpResolver("").resolveClientIp(request(PROXY_1, CLIENT)));
        assertEquals(PROXY_1, new ClientIpResolver(null).resolveClientIp(request(PROXY_1, CLIENT)));
    }

    @Test
    @DisplayName("X-Forwarded-For from a trusted proxy is used")
    void trustedProxy_forwardedForUsed() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");

        assertEquals(CLIENT, resolver.resolveClientIp(request(PROXY_1, CLIENT)));
    }

    @Test
    @DisplayName("Multiple trusted proxies: first untrusted address from the right wins")
    void multipleTrustedProxies_firstUntrustedFromRight() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");

        String forwardedFor = CLIENT + ", " + PROXY_1 + ", " + PROXY_2;
        assertEquals(CLIENT, resolver.resolveClientIp(request(PROXY_3, forwardedFor)));
    }

    @Test
    @DisplayName("Entries left of the first untrusted address may be spoofed and are ignored")
    void spoofedEntriesLeftOfClient_ignored() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");

        String forwardedFor = "203.0.113.99, " + CLIENT + ", " + PROXY_1;
        assertEquals(CLIENT, resolver.resolveClientIp(request(PROXY_2, forwardedFor)));
    }

    @Test
    @DisplayName("CIDR range matches proxy addresses inside it only")
    void cidrRange_matchesInsideOnly() {
        ClientIpResolver resolver = new ClientIpResolver("192.168.1.0/24");

        assertEquals(CLIENT, resolver.resolveClientIp(request("192.168.1.10", CLIENT)));
        assertEquals("192.168.2.10", resolver.resolveClientIp(request("192.168.2.10", CLIENT)));
    }

    @Test
    @DisplayName("Exact IP trusted proxy matches only that address")
    void exactIpProxy_matchesOnlyThatAddress() {
        ClientIpResolver resolver = new ClientIpResolver(PROXY_1);

        assertEquals(CLIENT, resolver.resolveClientIp(request(PROXY_1, CLIENT)));
        assertEquals(PROXY_2, resolver.resolveClientIp(request(PROXY_2, CLIENT)));
    }

    @Test
    @DisplayName("Chain of only trusted proxies resolves to the leftmost entry")
    void allTrustedChain_returnsLeftmost() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");

        assertEquals(PROXY_1, resolver.resolveClientIp(request(PROXY_3, PROXY_1 + ", " + PROXY_2)));
    }

    @Test
    @DisplayName("Trusted peer without X-Forwarded-For resolves to the remote address")
    void trustedPeerWithoutForwardedFor_returnsRemoteAddr() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");

        assertEquals(PROXY_1, resolver.resolveClientIp(request(PROXY_1, null)));
    }

    @Test
    @DisplayName("X-Real-IP is never trusted")
    void xRealIp_neverTrusted() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");
        MockHttpServletRequest request = request(DIRECT, null);
        request.addHeader("X-Real-IP", CLIENT);

        assertEquals(DIRECT, resolver.resolveClientIp(request));
    }

    @Test
    @DisplayName("Whitespace around chain entries and trusted-proxy entries is tolerated")
    void whitespace_tolerated() {
        ClientIpResolver resolver = new ClientIpResolver(" 10.0.0.0/8 , , 192.168.0.0/16 ");

        assertEquals(
                CLIENT, resolver.resolveClientIp(request(PROXY_2, " " + CLIENT + " , " + PROXY_1)));
    }
}
