package com.overseas.purchase.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Sanitized administrator view. Raw callbacks are deliberately excluded. */
@Data
public class AdminPaymentDetailDTO {
    private Long orderId;
    private Long transactionId;
    private String channel;
    private String transactionStatus;
    private String orderPaymentStatus;
    private String orderStatus;
    private String refundStatus;
    private BigDecimal amount;
    private String currency;
    private String gatewayTradeNo;
    private String adminRemark;
    private List<AuditEntry> audits;

    @Data
    public static class AuditEntry {
        private Long id;
        private Long adminUserId;
        private String action;
        private String beforeJson;
        private String afterJson;
        private LocalDateTime createTime;
    }
}
