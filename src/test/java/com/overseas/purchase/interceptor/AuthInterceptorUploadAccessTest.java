package com.overseas.purchase.interceptor;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.entity.User;
import com.overseas.purchase.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthInterceptorUploadAccessTest {

    private final AuthInterceptor authInterceptor = new AuthInterceptor(mock(JwtUtil.class), mock(UserMapper.class));

    @Test
    void unauthenticatedUploadPostRequiresLogin() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/upload/avatar");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = authInterceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void validJwtForDeletedUserIsRejected() {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.validateToken("old-token")).thenReturn(true);
        when(jwtUtil.getUserIdFromToken("old-token")).thenReturn(88L);
        when(jwtUtil.getRoleFromToken("old-token")).thenReturn("SELLER");
        UserMapper userMapper = mock(UserMapper.class);
        when(userMapper.selectById(88L)).thenReturn(null);
        AuthInterceptor interceptor = new AuthInterceptor(jwtUtil, userMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/private-file/100");
        request.addHeader("Authorization", "Bearer old-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void validJwtForEnabledUserRemainsAllowed() {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.validateToken("current-token")).thenReturn(true);
        when(jwtUtil.getUserIdFromToken("current-token")).thenReturn(89L);
        when(jwtUtil.getRoleFromToken("current-token")).thenReturn("SELLER");
        User activeUser = new User();
        activeUser.setId(89L);
        activeUser.setStatus(1);
        activeUser.setDeleted(0);
        UserMapper userMapper = mock(UserMapper.class);
        when(userMapper.selectById(89L)).thenReturn(activeUser);
        AuthInterceptor interceptor = new AuthInterceptor(jwtUtil, userMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/private-file/100");
        request.addHeader("Authorization", "Bearer current-token");

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(allowed).isTrue();
        assertThat(request.getAttribute("userId")).isEqualTo(89L);
    }

    @Test
    void validJwtOnPublicRecommendationRequestStillInjectsActiveUser() {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.validateToken("recommendation-token")).thenReturn(true);
        when(jwtUtil.getUserIdFromToken("recommendation-token")).thenReturn(91L);
        when(jwtUtil.getRoleFromToken("recommendation-token")).thenReturn("USER");
        User activeUser = new User();
        activeUser.setId(91L);
        activeUser.setStatus(1);
        activeUser.setDeleted(0);
        UserMapper userMapper = mock(UserMapper.class);
        when(userMapper.selectById(91L)).thenReturn(activeUser);
        AuthInterceptor interceptor = new AuthInterceptor(jwtUtil, userMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/product/detail/100/recommendations");
        request.addHeader("Authorization", "Bearer recommendation-token");

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(allowed).isTrue();
        assertThat(request.getAttribute("userId")).isEqualTo(91L);
        assertThat(request.getAttribute("role")).isEqualTo("USER");
    }

    @Test
    void deletedUserTokenOnPublicRequestFallsBackToAnonymous() {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.validateToken("deleted-public-token")).thenReturn(true);
        when(jwtUtil.getUserIdFromToken("deleted-public-token")).thenReturn(92L);
        UserMapper userMapper = mock(UserMapper.class);
        when(userMapper.selectById(92L)).thenReturn(null);
        AuthInterceptor interceptor = new AuthInterceptor(jwtUtil, userMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/product/detail/100/recommendations");
        request.addHeader("Authorization", "Bearer deleted-public-token");

        boolean allowed = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertThat(allowed).isTrue();
        assertThat(request.getAttribute("userId")).isNull();
        assertThat(request.getAttribute("role")).isNull();
    }

    @Test
    void validJwtForDisabledUserIsRejected() {
        JwtUtil jwtUtil = mock(JwtUtil.class);
        when(jwtUtil.validateToken("disabled-token")).thenReturn(true);
        when(jwtUtil.getUserIdFromToken("disabled-token")).thenReturn(90L);
        User disabledUser = new User();
        disabledUser.setId(90L);
        disabledUser.setStatus(0);
        disabledUser.setDeleted(0);
        UserMapper userMapper = mock(UserMapper.class);
        when(userMapper.selectById(90L)).thenReturn(disabledUser);
        AuthInterceptor interceptor = new AuthInterceptor(jwtUtil, userMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/private-file/100");
        request.addHeader("Authorization", "Bearer disabled-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/upload/avatar/not-found.png",
            "/api/upload/product/not-found.png",
            "/api/upload/community/not-found.png"
    })
    void unauthenticatedReadAllowsOnlyPublicAssetPaths(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = authInterceptor.preHandle(request, response, new Object());

        assertThat(allowed).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void unauthenticatedUploadsHeadRemainsPublicForStoredFiles() {
        MockHttpServletRequest request = new MockHttpServletRequest("HEAD", "/api/upload/avatar/not-found.png");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = authInterceptor.preHandle(request, response, new Object());

        assertThat(allowed).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/upload/kyc/not-found.png",
            "/api/upload/payment-proof/not-found.png",
            "/api/uploads/avatar/not-found.png",
            "/api/not-upload/avatar/not-found.png",
            "/api/private-file/100"
    })
    void unauthenticatedReadRejectsPrivateOrLegacyAssetPaths(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = authInterceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(401);
    }
}
