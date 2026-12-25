package com.overseas.purchase.service;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.mapper.AddressMapper;
import com.overseas.purchase.mapper.CartMapper;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.ProductMapper;
import com.overseas.purchase.mapper.UserMapper;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServicePrivateAssetLifecycleTest {

    @Test
    void deletingUserAlsoMakesOwnedPrivateAssetsUnreadable() {
        UserMapper userMapper = mock(UserMapper.class);
        ProductMapper productMapper = mock(ProductMapper.class);
        when(productMapper.selectList(any())).thenReturn(Collections.emptyList());
        PrivateUploadService privateUploadService = mock(PrivateUploadService.class);
        UserService service = new UserService(userMapper, mock(OrderMapper.class), mock(CartMapper.class),
                productMapper, mock(AddressMapper.class), mock(JwtUtil.class), mock(LegalService.class),
                mock(AdminAuditModerationService.class), mock(PasswordHashService.class), privateUploadService);

        service.deleteUser(12L);

        verify(privateUploadService).softDeleteAssetsOwnedBy(12L);
        verify(userMapper).deleteById(12L);
    }
}
