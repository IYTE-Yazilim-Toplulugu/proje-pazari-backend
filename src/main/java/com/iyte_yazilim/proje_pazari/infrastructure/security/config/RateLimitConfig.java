package com.iyte_yazilim.proje_pazari.infrastructure.security.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/** Rate-limit policies keyed to URL path prefixes. */
@Configuration
public class RateLimitConfig {

    public enum Policy {
        LOGIN(null, "/api/v1/auth/login/**", 5, 60),
        REGISTER(null, "/api/v1/auth/register/**", 5, 60),
        FORGOT_PASSWORD(null, "/api/v1/auth/forgot-password/**", 3, 60),
        RESET_PASSWORD(null, "/api/v1/auth/reset-password/**", 5, 60),
        RESEND_VERIFICATION(null, "/api/v1/auth/resend-verification/**", 3, 60),
        REFRESH(null, "/api/v1/auth/refresh/**", 30, 60),
        PROFILE_PICTURE(null, "/api/v1/users/me/profile-picture/**", 10, 3600),
        APPLY("POST", "/api/v1/projects/*/applications", 20, 3600),
        MESSAGE("POST", "/api/v1/applications/*/messages", 30, 60),
        UPLOAD("POST", "/api/v1/files", 30, 3600),
        REPORT("POST", "/api/v1/content/flags/**", 20, 3600),
        SEARCH("GET", "/api/v1/search/**", 60, 60);

        /** HTTP method the policy applies to; null means every method. */
        public final String method;

        public final PathPattern pattern;
        public final long limit;
        public final long windowSeconds;

        Policy(String method, String pattern, long limit, long windowSeconds) {
            this.method = method;
            this.pattern = PathPatternParser.defaultInstance.parse(pattern);
            this.limit = limit;
            this.windowSeconds = windowSeconds;
        }

        boolean matches(String requestMethod, PathContainer path) {
            return (method == null
                            || requestMethod == null
                            || method.equalsIgnoreCase(requestMethod))
                    && pattern.matches(path);
        }
    }

    /** Policy for a path regardless of method (first match wins). */
    public static Policy matchPolicy(String path) {
        return matchPolicy(null, path);
    }

    public static Policy matchPolicy(String method, String path) {
        PathContainer container = PathContainer.parsePath(path == null ? "" : path);
        for (Policy p : Policy.values()) {
            if (p.matches(method, container)) {
                return p;
            }
        }
        return null;
    }
}
