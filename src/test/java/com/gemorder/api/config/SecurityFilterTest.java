package com.gemorder.api.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class SecurityFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void healthEndpointAllowsWhitelistedIpWithoutApiKey() throws Exception {
        mockMvc.perform(get("/health").with(req -> {
                    req.setRemoteAddr("127.0.0.1");
                    return req;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    public void extractRejectsMissingApiKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile("pdf", "test.pdf", "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/api/extract").file(file).with(req -> {
                    req.setRemoteAddr("127.0.0.1");
                    return req;
                }))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    public void extractRejectsWrongApiKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile("pdf", "test.pdf", "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/api/extract").file(file)
                        .header("X-API-KEY", "wrong-key")
                        .with(req -> {
                            req.setRemoteAddr("127.0.0.1");
                            return req;
                        }))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    public void extractAcceptsValidApiKeyAndReachesControllerValidation() throws Exception {
        MockMultipartFile emptyFile = new MockMultipartFile("pdf", "empty.pdf", "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/api/extract").file(emptyFile)
                        .header("X-API-KEY", "test-only-api-key-do-not-use-in-prod")
                        .with(req -> {
                            req.setRemoteAddr("127.0.0.1");
                            return req;
                        }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("No PDF file provided. Please upload a file with parameter name 'pdf'."));
    }

    @Test
    public void blocksNonWhitelistedIpAddress() throws Exception {
        mockMvc.perform(get("/health").with(req -> {
                    req.setRemoteAddr("203.0.113.10");
                    return req;
                }))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    public void failsClosedWhenServerKeyIsStillPlaceholder() throws Exception {
        ApiKeyFilter filter = new ApiKeyFilter(true, ApiKeyFilter.PLACEHOLDER_KEY, false);
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/extract");
        req.setServletPath("/api/extract");
        req.setRequestURI("/api/extract");
        req.addHeader("X-API-KEY", ApiKeyFilter.PLACEHOLDER_KEY);
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = (r, s) -> {
            throw new AssertionError("Filter chain must not proceed when server key is placeholder");
        };

        filter.doFilter(req, res, chain);

        assertEquals(503, res.getStatus());
        assertTrue(res.getContentAsString().contains("not configured"));
    }
}
