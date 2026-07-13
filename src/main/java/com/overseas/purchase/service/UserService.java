package com.overseas.purchase.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.overseas.purchase.common.JwtUtil;
import com.overseas.purchase.dto.LoginDTO;
import com.overseas.purchase.dto.RegisterRequest;
import com.overseas.purchase.dto.UserDTO;
import com.overseas.purchase.dto.UserProfileUpdateDTO;
import com.overseas.purchase.entity.Address;
import com.overseas.purchase.entity.Cart;
import com.overseas.purchase.entity.Order;
import com.overseas.purchase.entity.Product;
import com.overseas.purchase.entity.User;
import com.overseas.purchase.mapper.AddressMapper;
import com.overseas.purchase.mapper.CartMapper;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.ProductMapper;
import com.overseas.purchase.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final OrderMapper orderMapper;
    private final CartMapper cartMapper;
    private final ProductMapper productMapper;
    private final AddressMapper addressMapper;
    private final JwtUtil jwtUtil;
    private final LegalService legalService;
    private final AdminAuditModerationService adminAuditModerationService;
    private final PasswordHashService passwordHashService;
    private final PrivateUploadService privateUploadService;

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> login(LoginDTO loginDTO) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, loginDTO.getUsername())
                .eq(User::getDeleted, 0));
        if (user == null) {
            throw new RuntimeException("Invalid username or password");
        }

        if (!passwordHashService.matches(loginDTO.getPassword(), user.getPassword())) {
            throw new RuntimeException("Invalid username or password");
        }
        if (user.getStatus() == 0) {
            throw new RuntimeException("Account disabled");
        }
        if (passwordHashService.needsUpgrade(user.getPassword())) {
            user.setPassword(passwordHashService.encode(loginDTO.getPassword()));
            userMapper.updateById(user);
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        UserDTO userDTO = new UserDTO();
        BeanUtils.copyProperties(user, userDTO);

        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", userDTO);
        return result;
    }

    public void register(RegisterRequest request) {
        legalService.validateRegisterConsent(request);

        User existUser = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, request.getUsername())
                .eq(User::getDeleted, 0));
        if (existUser != null) {
            throw new RuntimeException("Username already exists");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordHashService.encode(request.getPassword()));
        user.setNickname(request.getNickname());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setCountry(request.getCountry());
        user.setTermsVersion(request.getTermsVersion());
        user.setTermsAcceptedTime(LocalDateTime.now());
        user.setPrivacyVersion(request.getPrivacyVersion());
        user.setPrivacyAcceptedTime(LocalDateTime.now());

        if (!"SELLER".equals(request.getRole())) {
            user.setRole("USER");
        } else {
            user.setRole("SELLER");
        }
        if ("SELLER".equals(user.getRole())) {
            user.setKycStatus("UNSUBMITTED");
        }
        user.setStatus(1);
        userMapper.insert(user);
    }

    public UserDTO getUserById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null || user.getDeleted() == 1) {
            return null;
        }
        UserDTO userDTO = new UserDTO();
        BeanUtils.copyProperties(user, userDTO);
        return userDTO;
    }

    public Page<UserDTO> getUserList(Integer page, Integer size, String keyword) {
        Page<User> userPage = new Page<>(page, size);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getDeleted, 0);

        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(User::getUsername, keyword)
                    .or().like(User::getNickname, keyword)
                    .or().like(User::getEmail, keyword));
        }

        wrapper.orderByDesc(User::getCreateTime);
        Page<User> result = userMapper.selectPage(userPage, wrapper);

        Page<UserDTO> dtoPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        dtoPage.setRecords(result.getRecords().stream().map(user -> {
            UserDTO dto = new UserDTO();
            BeanUtils.copyProperties(user, dto);
            return dto;
        }).collect(Collectors.toList()));
        return dtoPage;
    }

    public void updateUserProfile(UserProfileUpdateDTO update) {
        User user = userMapper.selectById(update.getId());
        if (user == null || user.getDeleted() == 1) {
            throw new RuntimeException("User does not exist");
        }

        user.setNickname(update.getNickname());
        user.setAvatar(update.getAvatar());
        user.setEmail(update.getEmail());
        user.setPhone(update.getPhone());
        user.setCountry(update.getCountry());
        userMapper.updateById(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long id) {
        orderMapper.delete(new LambdaQueryWrapper<Order>().eq(Order::getBuyerId, id));
        cartMapper.delete(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, id));

        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>().eq(Product::getSellerId, id));
        for (Product product : products) {
            Long orderCount = orderMapper.selectCount(new LambdaQueryWrapper<Order>().eq(Order::getProductId, product.getId()));
            if (orderCount != null && orderCount > 0) {
                product.setStatus("OFF_SALE");
                productMapper.updateById(product);
            } else {
                productMapper.deleteById(product.getId());
            }
        }

        addressMapper.delete(new LambdaQueryWrapper<Address>().eq(Address::getUserId, id));
        privateUploadService.softDeleteAssetsOwnedBy(id);
        userMapper.deleteById(id);
    }

    @Transactional
    public void submitKyc(Long userId,
                          Long identityAssetId,
                          Long paymentQrAssetId,
                          String sourceDescription,
                          String remark) {
        User user = userMapper.selectById(userId);
        if (user == null || user.getDeleted() == 1) {
            throw new RuntimeException("User does not exist");
        }
        if (!"SELLER".equals(user.getRole())) {
            throw new RuntimeException("Only seller can submit KYC");
        }
        validateKycPayload(identityAssetId, paymentQrAssetId, sourceDescription);
        privateUploadService.bindSellerKyc(identityAssetId, paymentQrAssetId, userId);
        String kycFiles = buildKycFiles(identityAssetId, paymentQrAssetId, sourceDescription);

        Map<String, String> moderationFields = new LinkedHashMap<>();
        moderationFields.put("sellerId", String.valueOf(userId));
        moderationFields.put("kycFiles", kycFiles);
        moderationFields.put("sellerRemark", remark);
        AdminAuditModerationService.ModerationResult moderation = adminAuditModerationService
                .moderate("SELLER_KYC_SUBMISSION", moderationFields);

        user.setKycStatus("PENDING");
        user.setKycFiles(kycFiles);
        user.setKycRemark(adminAuditModerationService.buildAuditRemark(moderation, remark));
        userMapper.updateById(user);
    }

    @Transactional
    public void auditKyc(Long userId, String action, String remark) {
        User user = userMapper.selectById(userId);
        if (user == null || user.getDeleted() == 1) {
            throw new RuntimeException("User does not exist");
        }
        if (!"SELLER".equals(user.getRole())) {
            throw new RuntimeException("Not a seller");
        }

        if ("APPROVE".equalsIgnoreCase(action)) {
            user.setKycStatus("APPROVED");
        } else if ("REJECT".equalsIgnoreCase(action)) {
            user.setKycStatus("REJECTED");
        } else {
            throw new RuntimeException("Invalid action");
        }
        user.setKycRemark(remark);
        userMapper.updateById(user);
    }

    private void validateKycPayload(Long identityAssetId, Long paymentQrAssetId, String sourceDescription) {
        if (identityAssetId == null || paymentQrAssetId == null || !StringUtils.hasText(sourceDescription)) {
            throw new RuntimeException("KYC materials are required");
        }
    }

    private String buildKycFiles(Long identityAssetId, Long paymentQrAssetId, String sourceDescription) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("identityAssetId", identityAssetId);
        payload.put("paymentQrAssetId", paymentQrAssetId);
        payload.put("sourceDescription", sourceDescription.trim());
        try {
            return new ObjectMapper().writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to save KYC metadata", e);
        }
    }
}
