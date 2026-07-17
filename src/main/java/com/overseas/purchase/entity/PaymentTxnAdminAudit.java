package com.overseas.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Immutable audit row for an administrator payment adjustment.
 */
@Data
@TableName("payment_txn_admin_audit")
public class PaymentTxnAdminAudit {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long paymentTxnId;
    private Long orderId;
    private Long adminUserId;
    private String action;
    private String beforeJson;
    private String afterJson;
    private LocalDateTime createTime;
}
