package com.overseas.purchase.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.CorsFilter;

import javax.servlet.ServletException;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorsConfigTest {

    @Test
    void configuredOriginReceivesCredentialedCorsHeaders() throws Exception {
        MockHttpServletResponse response = preflight("https://shop.example", "https://shop.example,https://admin.example");

        assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("https://shop.example");
        assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
    }

    @Test
    void unconfiguredOriginDoesNotReceiveCorsPermission() throws Exception {
        MockHttpServletResponse response = preflight("https://attacker.example", "https://shop.example");

        assertThat(response.getHeader("Access-Control-Allow-Origin")).isNull();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void wildcardOriginIsRejectedWhenCredentialsAreEnabled() {
        assertThatThrownBy(() -> new CorsConfig("*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wildcard");
    }

    private MockHttpServletResponse preflight(String requestOrigin, String configuredOrigins)
            throws ServletException, IOException {
        CorsFilter filter = new CorsConfig(configuredOrigins).corsFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/product/list");
        request.addHeader("Origin", requestOrigin);
        request.addHeader("Access-Control-Request-Method", "GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
