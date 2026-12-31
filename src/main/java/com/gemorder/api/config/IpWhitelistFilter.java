package com.gemorder.api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * IP Whitelisting filter that restricts access to configured client IP prefixes.
 *
 * <p>Can be toggled off via {@code app.security.ip-whitelist.enabled=false} for cloud
 * or internet-facing deployments protected by API keys or an external gateway.
 * Forwarded proxy headers ({@code X-Forwarded-For}) are only consulted when
 * {@code app.security.ip-whitelist.trust-proxy-headers=true}.
 */
public class IpWhitelistFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(IpWhitelistFilter.class);

    private final boolean enabled;
    private final List<String> allowedPrefixes;
    private final boolean trustProxyHeaders;

    public IpWhitelistFilter(boolean enabled, String prefixesConfig, boolean trustProxyHeaders) {
        this.enabled = enabled;
        this.trustProxyHeaders = trustProxyHeaders;
        this.allowedPrefixes = prefixesConfig == null
                ? List.of()
                : Arrays.stream(prefixesConfig.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = getClientIp(request);
        boolean isAllowed = clientIp != null && allowedPrefixes.stream().anyMatch(clientIp::startsWith);

        if (!isAllowed) {
            log.warn("Access attempt blocked from non-whitelisted IP: {}", clientIp);
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                    "{\"success\":false,\"error\":\"Access denied. Your IP address is not in the configured whitelist.\"}"
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String getClientIp(HttpServletRequest request) {
        if (trustProxyHeaders) {
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                return xff.split(",")[0].trim();
            }
            String realIp = request.getHeader("X-Real-IP");
            if (realIp != null && !realIp.isBlank()) {
                return realIp.trim();
            }
        }
        return request.getRemoteAddr();
    }
}
