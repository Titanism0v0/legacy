package com.overseas.purchase.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.overseas.purchase.dto.AdminPaymentAdjustmentRequest;
import com.overseas.purchase.dto.AdminPaymentDetailDTO;
import com.overseas.purchase.entity.Order;
import com.overseas.purchase.entity.PaymentTxn;
import com.overseas.purchase.entity.PaymentTxnAdminAudit;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.PaymentTxnAdminAuditMapper;
import com.overseas.purchase.mapper.PaymentTxnMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminPaymentService {

    private static final Set<String> TXN_STATUSES = immutableSet(
            "WAIT_BUYER_PAY", "NOTPAY", "USERPAYING", "SUCCESS", "CLOSED",
            "VERIFY_FAILED", "SUBMITTED", "PROCESSING", "MANUAL_REVIEW");
    private static final Set<String> ORDER_PAYMENT_STATUSES = immutableSet(
            "UNPAID", "PROCESSING", "SUBMITTED", "PAID", "REJECTED",
            "CANCELLED", "REFUND_PENDING");
    private static final Set<String> REFUND_STATUSES = immutableSet(
            "REFUND_PROCESSING", "REFUND_APPROVED", "REFUND_REJECTED",
            "MANUAL_REVIEW", "SUCCESS");

    private final OrderMapper orderMapper;
    private final PaymentTxnMapper paymentTxnMapper;
    private final PaymentTxnAdminAuditMapper auditMapper;
    private final ObjectMapper objectMapper;

    public AdminPaymentDetailDTO detail(Long orderId) {
        Order order = requireOrder(orderId);
        PaymentTxn txn = requireLatestTxn(orderId);
        return toDetail(order, txn, findAudits(txn.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminPaymentDetailDTO adjust(Long orderId, AdminPaymentAdjustmentRequest request, Long adminUserId) {
        if (request == null || adminUserId == null) {
            throw new IllegalArgumentException("Invalid administrator payment adjustment");
        }
        Order order = requireOrder(orderId);
        PaymentTxn txn = requireLatestTxn(orderId);

        String transactionStatus = normalizeStatus(request.getTransactionStatus(), TXN_STATUSES,
                "Invalid transaction status");
        String orderPaymentStatus = normalizeStatus(request.getOrderPaymentStatus(), ORDER_PAYMENT_STATUSES,
                "Invalid order payment status");
        String refundStatus = normalizeStatus(request.getRefundStatus(), REFUND_STATUSES,
                "Invalid refund status");
        String gatewayTradeNo = normalizeText(request.getGatewayTradeNo());
        String adminRemark = normalizeText(request.getAdminRemark());
        if (gatewayTradeNo != null && gatewayTradeNo.length() > 64) {
            throw new IllegalArgumentException("Gateway trade number is too long");
        }
        if (adminRemark != null && adminRemark.length() > 500) {
            throw new IllegalArgumentException("Administrator remark is too long");
        }
        if (("UNPAID".equals(orderPaymentStatus) || "PROCESSING".equals(orderPaymentStatus))
                && isFulfilled(order.getStatus())) {
            throw new IllegalArgumentException("Fulfilled order payment status cannot be regressed");
        }

        boolean txnChanged = changed(transactionStatus, txn.getStatus())
                || changed(refundStatus, txn.getRefundStatus())
                || changed(gatewayTradeNo, txn.getGatewayTradeNo())
                || changed(adminRemark, txn.getAdminRemark());
        boolean orderChanged = changed(orderPaymentStatus, order.getPaymentStatus())
                || changed(refundStatus, order.getRefundStatus());
        boolean promotesOrder = "PAID".equals(orderPaymentStatus)
                && ("PENDING_PAYMENT".equals(order.getStatus()) || "PAYMENT_PROCESSING".equals(order.getStatus()));
        if (!txnChanged && !orderChanged && !promotesOrder) {
            throw new IllegalArgumentException("At least one payment field must change");
        }

        Map<String, Object> before = snapshot(order, txn);
        applyTxn(txn, transactionStatus, refundStatus, gatewayTradeNo, adminRemark);
        applyOrder(order, orderPaymentStatus, refundStatus);
        Map<String, Object> after = snapshot(order, txn);

        if (txnChanged) {
            txn.setUpdateTime(LocalDateTime.now());
            paymentTxnMapper.updateById(txn);
        }
        if (orderChanged || promotesOrder) {
            order.setUpdateTime(LocalDateTime.now());
            orderMapper.updateById(order);
        }

        PaymentTxnAdminAudit audit = new PaymentTxnAdminAudit();
        audit.setPaymentTxnId(txn.getId());
        audit.setOrderId(order.getId());
        audit.setAdminUserId(adminUserId);
        audit.setAction("ADJUST");
        audit.setBeforeJson(writeJson(before));
        audit.setAfterJson(writeJson(after));
        audit.setCreateTime(LocalDateTime.now());
        auditMapper.insert(audit);

        return toDetail(order, txn, findAudits(txn.getId()));
    }

    private void applyTxn(PaymentTxn txn, String status, String refundStatus,
                          String gatewayTradeNo, String adminRemark) {
        if (status != null) {
            txn.setStatus(status);
        }
        if (refundStatus != null) {
            txn.setRefundStatus(refundStatus);
        }
        if (gatewayTradeNo != null) {
            txn.setGatewayTradeNo(gatewayTradeNo);
        }
        if (adminRemark != null) {
            txn.setAdminRemark(adminRemark);
        }
    }

    private void applyOrder(Order order, String paymentStatus, String refundStatus) {
        if (paymentStatus != null) {
            order.setPaymentStatus(paymentStatus);
            if ("PAID".equals(paymentStatus)
                    && ("PENDING_PAYMENT".equals(order.getStatus())
                    || "PAYMENT_PROCESSING".equals(order.getStatus()))) {
                order.setStatus("PENDING_SHIPMENT");
            }
        }
        if (refundStatus != null) {
            order.setRefundStatus(refundStatus);
        }
    }

    private Map<String, Object> snapshot(Order order, PaymentTxn txn) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("transactionStatus", txn.getStatus());
        values.put("orderPaymentStatus", order.getPaymentStatus());
        values.put("orderStatus", order.getStatus());
        values.put("refundStatus", txn.getRefundStatus());
        values.put("gatewayTradeNo", txn.getGatewayTradeNo());
        values.put("adminRemark", txn.getAdminRemark());
        return values;
    }

    private AdminPaymentDetailDTO toDetail(Order order, PaymentTxn txn, List<PaymentTxnAdminAudit> audits) {
        AdminPaymentDetailDTO detail = new AdminPaymentDetailDTO();
        detail.setOrderId(order.getId());
        detail.setTransactionId(txn.getId());
        detail.setChannel(txn.getChannel());
        detail.setTransactionStatus(txn.getStatus());
        detail.setOrderPaymentStatus(order.getPaymentStatus());
        detail.setOrderStatus(order.getStatus());
        detail.setRefundStatus(txn.getRefundStatus());
        detail.setAmount(txn.getAmount());
        detail.setCurrency(txn.getCurrency());
        detail.setGatewayTradeNo(txn.getGatewayTradeNo());
        detail.setAdminRemark(txn.getAdminRemark());
        List<AdminPaymentDetailDTO.AuditEntry> entries = new ArrayList<>();
        for (PaymentTxnAdminAudit audit : audits) {
            AdminPaymentDetailDTO.AuditEntry entry = new AdminPaymentDetailDTO.AuditEntry();
            entry.setId(audit.getId());
            entry.setAdminUserId(audit.getAdminUserId());
            entry.setAction(audit.getAction());
            entry.setBeforeJson(audit.getBeforeJson());
            entry.setAfterJson(audit.getAfterJson());
            entry.setCreateTime(audit.getCreateTime());
            entries.add(entry);
        }
        detail.setAudits(entries);
        return detail;
    }

    private Order requireOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new RuntimeException("Order does not exist");
        }
        return order;
    }

    private PaymentTxn requireLatestTxn(Long orderId) {
        PaymentTxn txn = paymentTxnMapper.selectOne(new LambdaQueryWrapper<PaymentTxn>()
                .eq(PaymentTxn::getOrderId, orderId)
                .eq(PaymentTxn::getDeleted, 0)
                .orderByDesc(PaymentTxn::getId)
                .last("LIMIT 1"));
        if (txn == null) {
            throw new RuntimeException("Payment transaction does not exist");
        }
        return txn;
    }

    private List<PaymentTxnAdminAudit> findAudits(Long paymentTxnId) {
        List<PaymentTxnAdminAudit> audits = auditMapper.selectList(
                new LambdaQueryWrapper<PaymentTxnAdminAudit>()
                        .eq(PaymentTxnAdminAudit::getPaymentTxnId, paymentTxnId)
                        .orderByDesc(PaymentTxnAdminAudit::getCreateTime)
                        .orderByDesc(PaymentTxnAdminAudit::getId));
        return audits == null ? Collections.emptyList() : audits;
    }

    private String normalizeStatus(String value, Set<String> allowlist, String error) {
        String normalized = normalizeText(value);
        if (normalized == null) {
            return null;
        }
        normalized = normalized.toUpperCase(Locale.ROOT);
        if (!allowlist.contains(normalized)) {
            throw new IllegalArgumentException(error);
        }
        return normalized;
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private boolean changed(String requested, String existing) {
        return requested != null && !Objects.equals(requested, existing);
    }

    private boolean isFulfilled(String status) {
        return status != null && !"PENDING_PAYMENT".equals(status) && !"PAYMENT_PROCESSING".equals(status);
    }

    private String writeJson(Map<String, Object> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to create payment audit", e);
        }
    }

    private static Set<String> immutableSet(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }
}
