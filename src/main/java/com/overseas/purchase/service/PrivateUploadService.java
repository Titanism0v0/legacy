package com.overseas.purchase.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.overseas.purchase.entity.Order;
import com.overseas.purchase.entity.UploadAsset;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.UploadAssetMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

/** Stores and authorizes KYC and payment-proof images outside the public static tree. */
@Service
@RequiredArgsConstructor
public class PrivateUploadService {

    public static final String KYC_IDENTITY = "KYC_IDENTITY";
    public static final String KYC_PAYMENT_QR = "KYC_PAYMENT_QR";
    public static final String PAYMENT_PROOF = "PAYMENT_PROOF";
    public static final String SELLER_KYC = "SELLER_KYC";
    public static final String ORDER = "ORDER";

    private final UploadAssetMapper uploadAssetMapper;
    private final OrderMapper orderMapper;

    @Value("${file.upload.path:./uploads/}")
    private String uploadDir;

    @Transactional(rollbackFor = Exception.class)
    public UploadAsset savePrivate(MultipartFile file, Long ownerUserId, String assetType, String extension) throws IOException {
        if (ownerUserId == null || !isKnownType(assetType)) {
            throw new IllegalArgumentException("Invalid private upload request");
        }
        String normalizedExtension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        if (!"jpg".equals(normalizedExtension) && !"jpeg".equals(normalizedExtension)
                && !"png".equals(normalizedExtension) && !"gif".equals(normalizedExtension)) {
            throw new IllegalArgumentException("Unsupported private upload type");
        }

        String folder = PAYMENT_PROOF.equals(assetType) ? "private/payment-proof" : "private/kyc";
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + normalizedExtension;
        String relativePath = folder + "/" + fileName;
        Path destination = resolveRelativePath(relativePath);
        Files.createDirectories(destination.getParent());
        boolean fileWritten = false;
        try {
            file.transferTo(destination.toFile());
            fileWritten = true;

            UploadAsset asset = new UploadAsset();
            asset.setOwnerUserId(ownerUserId);
            asset.setAssetType(assetType);
            asset.setRelativePath(relativePath);
            asset.setCreateTime(LocalDateTime.now());
            asset.setDeleted(0);
            uploadAssetMapper.insert(asset);
            return asset;
        } catch (IOException | RuntimeException ex) {
            if (fileWritten) {
                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupEx) {
                    ex.addSuppressed(cleanupEx);
                }
            }
            throw ex;
        }
    }

    public UploadAsset findActive(Long assetId) {
        if (assetId == null) {
            return null;
        }
        UploadAsset asset = uploadAssetMapper.selectById(assetId);
        return asset == null || Integer.valueOf(1).equals(asset.getDeleted()) ? null : asset;
    }

    public UploadAsset requireOwnedUnbound(Long assetId, Long ownerUserId, String expectedType) {
        UploadAsset asset = findActive(assetId);
        if (asset == null || !ownerUserId.equals(asset.getOwnerUserId())
                || !expectedType.equals(asset.getAssetType()) || asset.getBoundId() != null) {
            throw new RuntimeException("Private asset is invalid or unavailable");
        }
        return asset;
    }

    public UploadAsset requireBoundSellerPaymentQr(Long assetId, Long sellerId) {
        UploadAsset asset = findActive(assetId);
        if (asset == null || !KYC_PAYMENT_QR.equals(asset.getAssetType())
                || !SELLER_KYC.equals(asset.getBoundType()) || !sellerId.equals(asset.getBoundId())) {
            throw new RuntimeException("Seller payment QR code is not configured");
        }
        return asset;
    }

    @Transactional(rollbackFor = Exception.class)
    public void bindSellerKyc(Long identityAssetId, Long paymentQrAssetId, Long sellerId) {
        UploadAsset identity = requireOwnedUnbound(identityAssetId, sellerId, KYC_IDENTITY);
        UploadAsset paymentQr = requireOwnedUnbound(paymentQrAssetId, sellerId, KYC_PAYMENT_QR);
        bind(identity, SELLER_KYC, sellerId);
        bind(paymentQr, SELLER_KYC, sellerId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void bindPaymentProof(Long assetId, Long buyerId, Long orderId) {
        UploadAsset proof = requireOwnedUnbound(assetId, buyerId, PAYMENT_PROOF);
        bind(proof, ORDER, orderId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void softDeleteAssetsOwnedBy(Long ownerUserId) {
        if (ownerUserId == null) {
            return;
        }
        uploadAssetMapper.update(null, new LambdaUpdateWrapper<UploadAsset>()
                .eq(UploadAsset::getOwnerUserId, ownerUserId)
                .eq(UploadAsset::getDeleted, 0)
                .set(UploadAsset::getDeleted, 1));
    }

    public boolean canRead(UploadAsset asset, Long userId, String role) {
        if (asset == null || userId == null) {
            return false;
        }
        if ("ADMIN".equals(role) || userId.equals(asset.getOwnerUserId())) {
            return true;
        }
        if (PAYMENT_PROOF.equals(asset.getAssetType()) && ORDER.equals(asset.getBoundType())) {
            return hasOrderAccess(asset.getBoundId(), userId);
        }
        return false;
    }

    public boolean canRead(UploadAsset asset, Long userId, String role, Long orderId) {
        if (canRead(asset, userId, role)) {
            return true;
        }
        return KYC_PAYMENT_QR.equals(asset == null ? null : asset.getAssetType())
                && SELLER_KYC.equals(asset.getBoundType())
                && orderId != null
                && canReadSellerPaymentQrForOrder(asset, userId, orderId);
    }

    public Path resolveFile(UploadAsset asset) {
        if (asset == null || !StringUtils.hasText(asset.getRelativePath())) {
            throw new IllegalArgumentException("Missing private asset path");
        }
        return resolveRelativePath(asset.getRelativePath());
    }

    private void bind(UploadAsset asset, String boundType, Long boundId) {
        int updated = uploadAssetMapper.update(null, new UpdateWrapper<UploadAsset>()
                .eq("id", asset.getId())
                .eq("owner_user_id", asset.getOwnerUserId())
                .eq("asset_type", asset.getAssetType())
                .eq("deleted", 0)
                .isNull("bound_id")
                .set("bound_type", boundType)
                .set("bound_id", boundId));
        if (updated != 1) {
            throw new RuntimeException("Private asset was already bound or is no longer available");
        }
    }

    private boolean canReadSellerPaymentQrForOrder(UploadAsset asset, Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        return order != null && Integer.valueOf(0).equals(order.getDeleted())
                && asset.getBoundId().equals(order.getSellerId())
                && userId.equals(order.getBuyerId())
                && ("PENDING_PAYMENT".equals(order.getStatus())
                || "PAYMENT_PROCESSING".equals(order.getStatus()));
    }

    private boolean hasOrderAccess(Long orderId, Long userId) {
        if (orderId == null) {
            return false;
        }
        Order order = orderMapper.selectById(orderId);
        return order != null && Integer.valueOf(0).equals(order.getDeleted())
                && (userId.equals(order.getBuyerId()) || userId.equals(order.getSellerId()));
    }

    private Path resolveRelativePath(String relativePath) {
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path resolved = base.resolve(relativePath).normalize();
        if (!resolved.startsWith(base.resolve("private"))) {
            throw new IllegalArgumentException("Invalid private asset path");
        }
        return resolved;
    }

    private boolean isKnownType(String assetType) {
        return KYC_IDENTITY.equals(assetType)
                || KYC_PAYMENT_QR.equals(assetType)
                || PAYMENT_PROOF.equals(assetType);
    }
}
