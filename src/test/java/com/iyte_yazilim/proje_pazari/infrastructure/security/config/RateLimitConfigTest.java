package com.iyte_yazilim.proje_pazari.infrastructure.security.config;

import static org.junit.jupiter.api.Assertions.*;

import com.iyte_yazilim.proje_pazari.infrastructure.security.config.RateLimitConfig.Policy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RateLimitConfigTest {

    @Test
    @DisplayName("matchPolicy returns LOGIN for /api/v1/auth/login")
    void matchPolicy_login() {
        assertEquals(Policy.LOGIN, RateLimitConfig.matchPolicy("/api/v1/auth/login"));
    }

    @Test
    @DisplayName("matchPolicy returns REGISTER for /api/v1/auth/register")
    void matchPolicy_register() {
        assertEquals(Policy.REGISTER, RateLimitConfig.matchPolicy("/api/v1/auth/register"));
    }

    @Test
    @DisplayName("matchPolicy returns FORGOT_PASSWORD")
    void matchPolicy_forgotPassword() {
        assertEquals(
                Policy.FORGOT_PASSWORD,
                RateLimitConfig.matchPolicy("/api/v1/auth/forgot-password"));
    }

    @Test
    @DisplayName("matchPolicy returns RESET_PASSWORD")
    void matchPolicy_resetPassword() {
        assertEquals(
                Policy.RESET_PASSWORD, RateLimitConfig.matchPolicy("/api/v1/auth/reset-password"));
    }

    @Test
    @DisplayName("matchPolicy returns RESEND_VERIFICATION")
    void matchPolicy_resendVerification() {
        assertEquals(
                Policy.RESEND_VERIFICATION,
                RateLimitConfig.matchPolicy("/api/v1/auth/resend-verification"));
    }

    @Test
    @DisplayName("matchPolicy returns REFRESH")
    void matchPolicy_refresh() {
        assertEquals(Policy.REFRESH, RateLimitConfig.matchPolicy("/api/v1/auth/refresh"));
    }

    @Test
    @DisplayName("matchPolicy returns PROFILE_PICTURE")
    void matchPolicy_profilePicture() {
        assertEquals(
                Policy.PROFILE_PICTURE,
                RateLimitConfig.matchPolicy("/api/v1/users/me/profile-picture"));
    }

    @Test
    @DisplayName("matchPolicy returns null for unmatched path")
    void matchPolicy_unknown_returnsNull() {
        assertNull(RateLimitConfig.matchPolicy("/api/v1/projects"));
        assertNull(RateLimitConfig.matchPolicy("/health"));
        assertNull(RateLimitConfig.matchPolicy(""));
    }

    @Test
    @DisplayName("Each policy has positive limit and window")
    void policies_havePositiveLimitAndWindow() {
        for (Policy p : Policy.values()) {
            assertTrue(p.limit > 0, p + " limit must be positive");
            assertTrue(p.windowSeconds > 0, p + " windowSeconds must be positive");
        }
    }

    @Test
    @DisplayName("write actions are limited by method and path pattern")
    void matchPolicy_writeActions() {
        assertEquals(
                Policy.APPLY,
                RateLimitConfig.matchPolicy("POST", "/api/v1/projects/01ABC/applications"));
        assertEquals(
                Policy.MESSAGE,
                RateLimitConfig.matchPolicy("POST", "/api/v1/applications/01ABC/messages"));
        assertEquals(Policy.UPLOAD, RateLimitConfig.matchPolicy("POST", "/api/v1/files"));
        assertEquals(
                Policy.REPORT,
                RateLimitConfig.matchPolicy("POST", "/api/v1/content/flags/PROJECT/01ABC"));
        assertEquals(Policy.SEARCH, RateLimitConfig.matchPolicy("GET", "/api/v1/search/projects"));
    }

    @Test
    @DisplayName("reads of the same resources are not limited")
    void matchPolicy_readsAreNotLimited() {
        assertNull(RateLimitConfig.matchPolicy("GET", "/api/v1/projects/01ABC/applications"));
        assertNull(RateLimitConfig.matchPolicy("GET", "/api/v1/applications/01ABC/messages"));
        assertNull(RateLimitConfig.matchPolicy("GET", "/api/v1/files/avatars/a.png"));
        assertNull(RateLimitConfig.matchPolicy("GET", "/api/v1/projects/01ABC"));
    }

    @Test
    @DisplayName("auth policies still apply to every method")
    void matchPolicy_authPoliciesIgnoreMethod() {
        assertEquals(Policy.LOGIN, RateLimitConfig.matchPolicy("POST", "/api/v1/auth/login"));
        assertNull(RateLimitConfig.matchPolicy("POST", "/api/v1/auth/loginx"));
    }
}
