package com.overseas.purchase.service;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.dto.LoginDTO;
import com.overseas.purchase.dto.RegisterRequest;
import com.overseas.purchase.entity.User;
import com.overseas.purchase.mapper.AddressMapper;
import com.overseas.purchase.mapper.CartMapper;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.ProductMapper;
import com.overseas.purchase.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.util.DigestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServicePasswordMigrationTest {

    @Test
    void successfulLegacyLoginPersistsBcryptHash() {
        Fixture fixture = new Fixture();
        User legacyUser = userWithPassword(DigestUtils.md5DigestAsHex("legacy-pass".getBytes()));
        when(fixture.userMapper.selectOne(any())).thenReturn(legacyUser);
        when(fixture.jwtUtil.generateToken(10L, "legacy", "USER")).thenReturn("token");

        fixture.service.login(login("legacy", "legacy-pass"));

        assertThat(legacyUser.getPassword()).startsWith("$2");
        verify(fixture.userMapper).updateById(legacyUser);
    }

    @Test
    void failedLegacyLoginDoesNotUpdateHash() {
        Fixture fixture = new Fixture();
        String legacyHash = DigestUtils.md5DigestAsHex("legacy-pass".getBytes());
        User legacyUser = userWithPassword(legacyHash);
        when(fixture.userMapper.selectOne(any())).thenReturn(legacyUser);

        assertThatThrownBy(() -> fixture.service.login(login("legacy", "wrong-pass")))
                .hasMessage("Invalid username or password");

        assertThat(legacyUser.getPassword()).isEqualTo(legacyHash);
        verify(fixture.userMapper, never()).updateById(any());
    }

    @Test
    void registrationStoresBcryptHash() {
        Fixture fixture = new Fixture();
        RegisterRequest request = new RegisterRequest();
        request.setUsername("new-user");
        request.setPassword("new-password");
        request.setNickname("new user");
        request.setRole("USER");
        when(fixture.userMapper.selectOne(any())).thenReturn(null);

        fixture.service.register(request);

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(fixture.userMapper).insert(captor.capture());
        assertThat(captor.getValue().getPassword()).startsWith("$2");
        assertThat(fixture.passwordHashService.matches("new-password", captor.getValue().getPassword())).isTrue();
    }

    private static LoginDTO login(String username, String password) {
        LoginDTO login = new LoginDTO();
        login.setUsername(username);
        login.setPassword(password);
        return login;
    }

    private static User userWithPassword(String password) {
        User user = new User();
        user.setId(10L);
        user.setUsername("legacy");
        user.setPassword(password);
        user.setRole("USER");
        user.setStatus(1);
        user.setDeleted(0);
        return user;
    }

    private static class Fixture {
        private final UserMapper userMapper = mock(UserMapper.class);
        private final JwtUtil jwtUtil = mock(JwtUtil.class);
        private final PasswordHashService passwordHashService = new PasswordHashService();
        private final UserService service = new UserService(
                userMapper,
                mock(OrderMapper.class),
                mock(CartMapper.class),
                mock(ProductMapper.class),
                mock(AddressMapper.class),
                jwtUtil,
                mock(LegalService.class),
                mock(AdminAuditModerationService.class),
                passwordHashService,
                mock(PrivateUploadService.class)
        );
    }
}
