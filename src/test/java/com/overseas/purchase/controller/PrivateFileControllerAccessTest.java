package com.overseas.purchase.controller;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.entity.UploadAsset;
import com.overseas.purchase.interceptor.AuthInterceptor;
import com.overseas.purchase.mapper.UserMapper;
import com.overseas.purchase.service.PrivateUploadService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PrivateFileControllerAccessTest {

    @Test
    void anonymousPrivateFileReadIsRejectedBeforeController() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PrivateFileController(mock(PrivateUploadService.class)))
                .addInterceptors(new AuthInterceptor(mock(JwtUtil.class), mock(UserMapper.class)))
                .build();

        mockMvc.perform(get("/private-file/100"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedStrangerIsRejectedWithForbidden() {
        PrivateUploadService service = mock(PrivateUploadService.class);
        UploadAsset asset = new UploadAsset();
        asset.setId(100L);
        when(service.findActive(100L)).thenReturn(asset);
        when(service.canRead(asset, 99L, "USER", null)).thenReturn(false);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/private-file/100");
        request.setAttribute("userId", 99L);
        request.setAttribute("role", "USER");

        assertThat(new PrivateFileController(service).readPrivateFile(100L, null, request).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void authorizedReadUsesNoStoreAndNosniffHeaders(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("proof.png");
        Files.write(file, new byte[] {1, 2, 3});
        PrivateUploadService service = mock(PrivateUploadService.class);
        UploadAsset asset = new UploadAsset();
        asset.setId(100L);
        when(service.findActive(100L)).thenReturn(asset);
        when(service.canRead(asset, 10L, "USER", null)).thenReturn(true);
        when(service.resolveFile(asset)).thenReturn(file);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/private-file/100");
        request.setAttribute("userId", 10L);
        request.setAttribute("role", "USER");

        org.springframework.http.ResponseEntity<?> response = new PrivateFileController(service)
                .readPrivateFile(100L, null, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getCacheControl()).contains("no-store").contains("private");
        assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(response.getHeaders().getFirst("Content-Disposition")).isEqualTo("inline");
    }
}
