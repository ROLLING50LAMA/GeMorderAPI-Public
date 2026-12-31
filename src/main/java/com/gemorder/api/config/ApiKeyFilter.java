package com.gemorder.api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;

/**
 * Stateless API Key authentication filter for {@code /api/**} endpoints.
 *
 * <p>Validates the {@code X-API-KEY} header (and optionally the {@code apiKey} query
 * parameter if explicitly enabled) using constant-time byte comparison. Fails closed
 * if API key authentication is enabled while the server key is blank or still set
 * to the default placeholder.
 */
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String PLACEHOLDER_KEY = "CHANGE_ME_REPLACE_WITH_YOUR_SECRET_KEY";

    private static final Logger log = LoggerFactory.getLogger(ApiKeyFilter.class);

    private final boolean enabled;
    private final String expectedApiKey;
    private final boolean allowQueryParam;

    public ApiKeyFilter(boolean enabled, String expectedApiKey, boolean allowQueryParam) {
        this.enabled = enabled;
        this.expectedApiKey = expectedApiKey != null ? expectedApiKey.trim() : "";
        this.allowQueryParam = allowQueryParam;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
        String uri = request.getRequestURI();
        String path = uri != null && uri.startsWith(contextPath) ? uri.substring(contextPath.length()) : request.getServletPath();

        if (path != null && path.startsWith("/api/")) {
            if (!enabled) {
                grantStatelessAuth("AnonymousApiClient");
                filterChain.doFilter(request, response);
                return;
            }

            if (isUnconfiguredKey(expectedApiKey)) {
                log.error("Rejected request to {} because app.security.api-key is not configured.", path);
                writeJsonError(
                        response,
                        HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "Server API key is not configured. Set GEM_API_KEY or app.security.api-key before calling /api/*."
                );
                return;
            }

            String clientApiKey = request.getHeader("X-API-KEY");
            if ((clientApiKey == null || clientApiKey.isEmpty()) && allowQueryParam) {
                clientApiKey = request.getParameter("apiKey");
            }

            if (clientApiKey == null || !constantTimeEquals(expectedApiKey, clientApiKey)) {
                log.warn("Invalid or missing API key for request to: {}", path);
                writeJsonError(
                        response,
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Unauthorized. Invalid or missing X-API-KEY header."
                );
                return;
            }

            grantStatelessAuth("ApiClient");
        }

        filterChain.doFilter(request, response);
    }

    public static boolean isUnconfiguredKey(String key) {
        return key == null || key.isBlank() || PLACEHOLDER_KEY.equals(key);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static void grantStatelessAuth(String principal) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private static void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        String escaped = message.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"success\":false,\"error\":\"" + escaped + "\"}");
    }
}
