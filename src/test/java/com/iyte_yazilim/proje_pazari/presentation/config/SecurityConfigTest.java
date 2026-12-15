package com.iyte_yazilim.proje_pazari.presentation.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

class SecurityConfigTest {

    @Test
    @DisplayName("Management port -1 matches no request")
    void managementPortMatcher_whenPortUnset_matchesNothing() {
        SecurityConfig config = new SecurityConfig(null, null, null, null);
        ReflectionTestUtils.setField(config, "managementServerPort", -1);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setLocalPort(8081);

        assertFalse(config.managementPortRequestMatcher().matches(request));
    }

    @Test
    @DisplayName("Management port matcher matches only the configured local port")
    void managementPortMatcher_whenPortSet_matchesConfiguredPortOnly() {
        SecurityConfig config = new SecurityConfig(null, null, null, null);
        ReflectionTestUtils.setField(config, "managementServerPort", 8081);

        MockHttpServletRequest managementRequest = new MockHttpServletRequest();
        managementRequest.setLocalPort(8081);
        assertTrue(config.managementPortRequestMatcher().matches(managementRequest));

        MockHttpServletRequest mainPortRequest = new MockHttpServletRequest();
        mainPortRequest.setLocalPort(8080);
        assertFalse(config.managementPortRequestMatcher().matches(mainPortRequest));
    }
}
