package com.overseas.purchase.config;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.interceptor.AuthInterceptor;
import com.overseas.purchase.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.config.annotation.InterceptorRegistration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class WebConfigSecurityEndpointTest {

    @Test
    void passwordContactResetIsNotExcludedButPaymentNotificationsAre() throws Exception {
        InterceptorRegistry registry = new InterceptorRegistry();
        WebConfig webConfig = new WebConfig(new AuthInterceptor(mock(JwtUtil.class), mock(UserMapper.class)));

        webConfig.addInterceptors(registry);

        List<String> excludePatterns = excludePatterns(registrations(registry).get(0));
        assertThat(excludePatterns)
                .doesNotContain("/user/reset-password-by-contact")
                .contains("/payment/notify/wechat", "/payment/notify/alipay", "/actuator/health/**");
    }

    @SuppressWarnings("unchecked")
    private List<InterceptorRegistration> registrations(InterceptorRegistry registry) throws Exception {
        Field field = InterceptorRegistry.class.getDeclaredField("registrations");
        field.setAccessible(true);
        return (List<InterceptorRegistration>) field.get(registry);
    }

    @SuppressWarnings("unchecked")
    private List<String> excludePatterns(InterceptorRegistration registration) throws Exception {
        Field field = InterceptorRegistration.class.getDeclaredField("excludePatterns");
        field.setAccessible(true);
        return (List<String>) field.get(registration);
    }
}
