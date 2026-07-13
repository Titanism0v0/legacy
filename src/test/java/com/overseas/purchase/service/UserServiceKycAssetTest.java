package com.overseas.purchase.service;

import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.entity.User;
import com.overseas.purchase.mapper.AddressMapper;
import com.overseas.purchase.mapper.CartMapper;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.ProductMapper;
import com.overseas.purchase.mapper.UserMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceKycAssetTest {

    @Test
    void sellerKycBindsPrivateAssetsAndStoresOnlyAssetIds() {
        UserMapper userMapper = mock(UserMapper.class);
        PrivateUploadService privateUploadService = mock(PrivateUploadService.class);
        AdminAuditModerationService moderationService = mock(AdminAuditModerationService.class);
        User seller = new User();
        seller.setId(10L);
        seller.setRole("SELLER");
        seller.setDeleted(0);
        when(userMapper.selectById(10L)).thenReturn(seller);
        when(moderationService.moderate(any(), any())).thenReturn(
                new AdminAuditModerationService.ModerationResult("SELLER_KYC_SUBMISSION", "ALLOW", null, "LOW", "ok", "", ""));

        UserService service = new UserService(userMapper, mock(OrderMapper.class), mock(CartMapper.class),
                mock(ProductMapper.class), mock(AddressMapper.class), mock(JwtUtil.class), mock(LegalService.class),
                moderationService, mock(PasswordHashService.class), privateUploadService);
        service.submitKyc(10L, 101L, 102L, "verified source", "remark");

        verify(privateUploadService).bindSellerKyc(101L, 102L, 10L);
        verify(userMapper).updateById(seller);
        assertThat(seller.getKycFiles()).contains("\"identityAssetId\":101")
                .contains("\"paymentQrAssetId\":102")
                .doesNotContain("/upload/");
    }
}
