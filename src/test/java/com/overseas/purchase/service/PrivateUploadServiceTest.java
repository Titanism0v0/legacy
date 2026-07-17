package com.overseas.purchase.service;

import com.overseas.purchase.entity.Order;
import com.overseas.purchase.entity.UploadAsset;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.UploadAssetMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrivateUploadServiceTest {

    @Test
    void kycIdentityAllowsOnlyOwnerAndAdmin() {
        PrivateUploadService service = serviceWithOrder(null);
        UploadAsset kyc = asset(PrivateUploadService.KYC_IDENTITY, 10L, PrivateUploadService.SELLER_KYC, 10L);

        assertThat(service.canRead(kyc, 10L, "SELLER")).isTrue();
        assertThat(service.canRead(kyc, 1L, "ADMIN")).isTrue();
        assertThat(service.canRead(kyc, 99L, "USER")).isFalse();
    }

    @Test
    void paymentProofAllowsBuyerSellerAndAdminAfterOrderBinding() {
        Order order = new Order();
        order.setId(88L);
        order.setBuyerId(20L);
        order.setSellerId(30L);
        order.setStatus("PENDING_PAYMENT");
        order.setDeleted(0);
        PrivateUploadService service = serviceWithOrder(order);
        UploadAsset proof = asset(PrivateUploadService.PAYMENT_PROOF, 20L, PrivateUploadService.ORDER, 88L);

        assertThat(service.canRead(proof, 20L, "USER")).isTrue();
        assertThat(service.canRead(proof, 30L, "SELLER")).isTrue();
        assertThat(service.canRead(proof, 1L, "ADMIN")).isTrue();
        assertThat(service.canRead(proof, 99L, "USER")).isFalse();
    }

    @Test
    void hiddenBuyerCannotReadOwnedHistoricalPaymentProof() {
        Order order = new Order();
        order.setId(88L);
        order.setBuyerId(20L);
        order.setSellerId(30L);
        order.setBuyerHidden(1);
        order.setSellerHidden(0);
        order.setDeleted(0);
        PrivateUploadService service = serviceWithOrder(order);
        UploadAsset proof = asset(PrivateUploadService.PAYMENT_PROOF, 20L, PrivateUploadService.ORDER, 88L);

        assertThat(service.canRead(proof, 20L, "USER")).isFalse();
        assertThat(service.canRead(proof, 30L, "SELLER")).isTrue();
        assertThat(service.canRead(proof, 1L, "ADMIN")).isTrue();
    }

    @Test
    void buyerCannotReadHistoricalSellerPaymentQrThroughAnOrder() {
        Order order = new Order();
        order.setId(88L);
        order.setBuyerId(20L);
        order.setSellerId(30L);
        order.setStatus("PENDING_PAYMENT");
        order.setDeleted(0);
        PrivateUploadService service = serviceWithOrder(order);
        UploadAsset qr = asset(PrivateUploadService.KYC_PAYMENT_QR, 30L, PrivateUploadService.SELLER_KYC, 30L);

        assertThat(service.canRead(qr, 20L, "USER", 88L)).isFalse();
        assertThat(service.canRead(qr, 99L, "USER", 88L)).isFalse();
    }

    @Test
    void completedOrderCannotBeUsedToReadSellerPaymentQr() {
        Order order = new Order();
        order.setId(88L);
        order.setBuyerId(20L);
        order.setSellerId(30L);
        order.setStatus("COMPLETED");
        order.setDeleted(0);
        PrivateUploadService service = serviceWithOrder(order);
        UploadAsset qr = asset(PrivateUploadService.KYC_PAYMENT_QR, 30L, PrivateUploadService.SELLER_KYC, 30L);

        assertThat(service.canRead(qr, 20L, "USER", 88L)).isFalse();
    }

    @Test
    void databaseFailureRemovesNewlyWrittenPrivateFile(@TempDir Path uploadDir) throws Exception {
        UploadAssetMapper assetMapper = mock(UploadAssetMapper.class);
        doThrow(new RuntimeException("database unavailable")).when(assetMapper).insert(any(UploadAsset.class));
        PrivateUploadService service = new PrivateUploadService(assetMapper, mock(OrderMapper.class));
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "identity.png", "image/png", new byte[] {1, 2, 3});

        assertThatThrownBy(() -> service.savePrivate(file, 20L, PrivateUploadService.KYC_IDENTITY, "png"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("database unavailable");

        assertThat(Files.walk(uploadDir).filter(Files::isRegularFile)).isEmpty();
    }

    @Test
    void retiredPrivateAssetTypesAreRejectedBeforeWriting(@TempDir Path uploadDir) throws Exception {
        PrivateUploadService service = new PrivateUploadService(mock(UploadAssetMapper.class), mock(OrderMapper.class));
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "retired.png", "image/png", new byte[] {1, 2, 3});

        assertThatThrownBy(() -> service.savePrivate(
                file, 20L, PrivateUploadService.KYC_PAYMENT_QR, "png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid private upload request");
        assertThatThrownBy(() -> service.savePrivate(
                file, 20L, PrivateUploadService.PAYMENT_PROOF, "png"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid private upload request");

        assertThat(Files.walk(uploadDir).filter(Files::isRegularFile)).isEmpty();
    }

    private static PrivateUploadService serviceWithOrder(Order order) {
        OrderMapper orderMapper = mock(OrderMapper.class);
        if (order != null) {
            when(orderMapper.selectById(order.getId())).thenReturn(order);
        }
        return new PrivateUploadService(mock(UploadAssetMapper.class), orderMapper);
    }

    private static UploadAsset asset(String type, Long owner, String boundType, Long boundId) {
        UploadAsset asset = new UploadAsset();
        asset.setAssetType(type);
        asset.setOwnerUserId(owner);
        asset.setBoundType(boundType);
        asset.setBoundId(boundId);
        asset.setDeleted(0);
        return asset;
    }
}
