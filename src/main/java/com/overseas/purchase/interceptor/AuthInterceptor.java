package com.overseas.purchase.interceptor;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.entity.User;
import com.overseas.purchase.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = request.getRequestURI();
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        boolean authenticated = populateActiveUserIfPresent(request, token);

        if (isPublicRequest(request, path)) {
            return true;
        }
        if (!authenticated) {
            response.setStatus(401);
            return false;
        }
        return true;
    }

    private boolean populateActiveUserIfPresent(HttpServletRequest request, String token) {
        if (token == null || token.isEmpty() || !jwtUtil.validateToken(token)) {
            return false;
        }
        Long userId = jwtUtil.getUserIdFromToken(token);
        if (!isEnabledUser(userId)) {
            return false;
        }
        request.setAttribute("userId", userId);
        request.setAttribute("role", jwtUtil.getRoleFromToken(token));
        return true;
    }

    private boolean isEnabledUser(Long userId) {
        if (userId == null) {
            return false;
        }
        User user = userMapper.selectById(userId);
        return user != null
                && Integer.valueOf(0).equals(user.getDeleted())
                && Integer.valueOf(1).equals(user.getStatus());
    }

    private boolean isPublicRequest(HttpServletRequest request, String path) {
        if (isPublicUploadRead(request, path)) {
            return true;
        }
        if (path.contains("/login")
                || path.contains("/register")
                || path.contains("/legal/current")
                || path.contains("/category/list")
                || path.contains("/category/top")
                || path.contains("/category/sub/")
                || path.contains("/product/list")
                || path.contains("/product/detail/")
                || path.contains("/order/status-flow")
                || path.contains("/seller-review/list")
                || path.contains("/payment/notify/wechat")
                || path.contains("/payment/notify/alipay")
                || path.contains("/static/")) {
            return true;
        }
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        if (path.contains("/admin/community")) {
            return false;
        }
        return path.contains("/community/posts");
    }

    private boolean isPublicUploadRead(HttpServletRequest request, String path) {
        boolean readMethod = "GET".equalsIgnoreCase(request.getMethod())
                || "HEAD".equalsIgnoreCase(request.getMethod());
        if (!readMethod) {
            return false;
        }
        String applicationPath = applicationPath(request, path);
        return applicationPath.startsWith("/upload/avatar/")
                || applicationPath.startsWith("/upload/product/")
                || applicationPath.startsWith("/upload/community/");
    }

    private String applicationPath(HttpServletRequest request, String path) {
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            return path.substring(contextPath.length());
        }
        // Tests and reverse-proxy wrappers may expose the configured context path only in the URI.
        return path.startsWith("/api/") ? path.substring("/api".length()) : path;
    }
}
