package com.gemorder.api.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Spring Security configuration combining configurable IP whitelisting,
 * stateless API key authentication, CORS policy, and HTTP security headers.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Value("${app.security.api-key.enabled:true}")
    private boolean apiKeyEnabled;

    @Value("${app.security.api-key:}")
    private String apiKey;

    @Value("${app.security.api-key.allow-query-param:false}")
    private boolean allowQueryParamApiKey;

    @Value("${app.security.ip-whitelist.enabled:true}")
    private boolean ipWhitelistEnabled;

    @Value("${app.security.ip-whitelist.allowed-prefixes:127.0.0.1,::1}")
    private String whitelistedIpPrefixes;

    @Value("${app.security.ip-whitelist.trust-proxy-headers:false}")
    private boolean trustProxyHeaders;

    @Value("${app.security.cors.allowed-origins:http://localhost:3000}")
    private String corsAllowedOrigins;

    @Value("${app.security.cors.allowed-methods:GET,POST,OPTIONS}")
    private String corsAllowedMethods;

    @Value("${app.security.cors.allowed-headers:Content-Type,X-API-KEY,Authorization}")
    private String corsAllowedHeaders;

    @PostConstruct
    void logSecurityPosture() {
        if (!apiKeyEnabled) {
            log.warn("SECURITY NOTICE: API key authentication is DISABLED (app.security.api-key.enabled=false).");
        } else if (ApiKeyFilter.isUnconfiguredKey(apiKey)) {
            log.warn("SECURITY ACTION REQUIRED: app.security.api-key is still using the default placeholder or is blank. "
                    + "Set GEM_API_KEY or app.security.api-key before calling /api/* endpoints.");
        }

        if (!ipWhitelistEnabled) {
            log.info("IP whitelisting is disabled (app.security.ip-whitelist.enabled=false).");
        } else {
            log.info("IP whitelisting enabled (trustProxyHeaders={}).", trustProxyHeaders);
        }
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        IpWhitelistFilter ipWhitelistFilter = new IpWhitelistFilter(
                ipWhitelistEnabled,
                whitelistedIpPrefixes,
                trustProxyHeaders
        );
        ApiKeyFilter apiKeyFilter = new ApiKeyFilter(
                apiKeyEnabled,
                apiKey,
                allowQueryParamApiKey
        );

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/health", "/error", "/", "/index.html", "/favicon.ico", "/*.js", "/*.css", "/*.svg", "/*.png").permitAll()
                .anyRequest().authenticated()
            )
            .headers(headers -> headers
                .frameOptions(frame -> frame.deny())
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:;"
                ))
            )
            .addFilterBefore(ipWhitelistFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(apiKeyFilter, IpWhitelistFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = splitCsv(corsAllowedOrigins);
        if (origins.contains("*")) {
            configuration.setAllowedOriginPatterns(List.of("*"));
        } else {
            configuration.setAllowedOrigins(origins);
        }
        configuration.setAllowedMethods(splitCsv(corsAllowedMethods));
        configuration.setAllowedHeaders(splitCsv(corsAllowedHeaders));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
