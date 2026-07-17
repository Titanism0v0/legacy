package com.overseas.purchase.dto;

import lombok.Data;

/** Fields an administrator is explicitly allowed to correct. */
@Data
public class AdminPaymentAdjustmentRequest {
    private String transactionStatus;
    private String orderPaymentStatus;
    private String refundStatus;
    private String gatewayTradeNo;
    private String adminRemark;
}
