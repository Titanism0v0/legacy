package com.overseas.purchase.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.overseas.purchase.dto.AdminPaymentAdjustmentRequest;
import com.overseas.purchase.dto.AdminPaymentDetailDTO;
import com.overseas.purchase.entity.Order;
import com.overseas.purchase.entity.PaymentTxn;
import com.overseas.purchase.entity.PaymentTxnAdminAudit;
import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.PaymentTxnAdminAuditMapper;
import com.overseas.purchase.mapper.PaymentTxnMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminPaymentServiceTest {

    private OrderMapper orderMapper;
    private PaymentTxnMapper paymentTxnMapper;
    private PaymentTxnAdminAuditMapper auditMapper;
    private Order order;
    private PaymentTxn txn;
    private AdminPaymentService service;

    @BeforeEach
    void setUp() {
        orderMapper = mock(OrderMapper.class);
        paymentTxnMapper = mock(PaymentTxnMapper.class);
        auditMapper = mock(PaymentTxnAdminAuditMapper.class);
        order = new Order();
        order.setId(10L);
        order.setStatus("PAYMENT_PROCESSING");
        order.setPaymentStatus("PROCESSING");
        order.setRefundStatus("NONE");
        order.setDeleted(0);
        txn = new PaymentTxn();
        txn.setId(100L);
        txn.setOrderId(10L);
        txn.setChannel("ALIPAY");
        txn.setStatus("WAIT_BUYER_PAY");
        txn.setAmount(new BigDecimal("123.45"));
        txn.setCurrency("CNY");
        txn.setDeleted(0);
        when(orderMapper.selectById(10L)).thenReturn(order);
        when(paymentTxnMapper.selectOne(any())).thenReturn(txn);
        service = new AdminPaymentService(orderMapper, paymentTxnMapper, auditMapper, new ObjectMapper());
    }

    @Test
    void adjustsOnlyAllowedFieldsAndWritesAudit() {
        AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
        request.setTransactionStatus("success");
        request.setOrderPaymentStatus("paid");
        request.setGatewayTradeNo("GW-REVIEWED-1");
        request.setAdminRemark("verified against gateway console");

        service.adjust(10L, request, 1L);

        assertThat(txn.getStatus()).isEqualTo("SUCCESS");
        assertThat(txn.getGatewayTradeNo()).isEqualTo("GW-REVIEWED-1");
        assertThat(order.getPaymentStatus()).isEqualTo("PAID");
        assertThat(order.getStatus()).isEqualTo("PENDING_SHIPMENT");
        verify(paymentTxnMapper).updateById(txn);
        verify(orderMapper).updateById(order);
        ArgumentCaptor<PaymentTxnAdminAudit> captor = ArgumentCaptor.forClass(PaymentTxnAdminAudit.class);
        verify(auditMapper).insert(captor.capture());
        assertThat(captor.getValue().getBeforeJson()).contains("WAIT_BUYER_PAY");
        assertThat(captor.getValue().getAfterJson()).contains("SUCCESS");
        assertThat(captor.getValue().getAdminUserId()).isEqualTo(1L);
    }

    @Test
    void invalidTransactionStatusPerformsNoWrite() {
        AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
        request.setTransactionStatus("FORGED");

        assertThatThrownBy(() -> service.adjust(10L, request, 1L))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoWrites();
    }

    @Test
    void overlongRemarkPerformsNoWrite() {
        AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
        request.setAdminRemark(repeat('x', 501));

        assertThatThrownBy(() -> service.adjust(10L, request, 1L))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoWrites();
    }

    @Test
    void blankAdjustmentPerformsNoWrite() {
        assertThatThrownBy(() -> service.adjust(10L, new AdminPaymentAdjustmentRequest(), 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("At least one payment field must change");
        verifyNoWrites();
    }

    @Test
    void missingTransactionPerformsNoWrite() {
        when(paymentTxnMapper.selectOne(any())).thenReturn(null);
        AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
        request.setTransactionStatus("SUCCESS");

        assertThatThrownBy(() -> service.adjust(10L, request, 1L))
                .hasMessage("Payment transaction does not exist");
        verifyNoWrites();
    }

    @Test
    void auditFailureIsPropagatedForTransactionRollback() {
        AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
        request.setTransactionStatus("SUCCESS");
        doThrow(new RuntimeException("audit unavailable")).when(auditMapper).insert(any());

        assertThatThrownBy(() -> service.adjust(10L, request, 1L))
                .hasMessage("audit unavailable");
    }

    @Test
    void fulfilledOrderCannotRegressToUnpaid() {
        order.setStatus("SHIPPED");
        AdminPaymentAdjustmentRequest request = new AdminPaymentAdjustmentRequest();
        request.setOrderPaymentStatus("UNPAID");

        assertThatThrownBy(() -> service.adjust(10L, request, 1L))
                .hasMessage("Fulfilled order payment status cannot be regressed");
        verifyNoWrites();
    }

    @Test
    void administratorDetailDtoCannotExposeRawCallback() {
        assertThat(Arrays.stream(AdminPaymentDetailDTO.class.getDeclaredFields())
                .noneMatch(field -> "notifyRaw".equals(field.getName()))).isTrue();
    }

    private void verifyNoWrites() {
        verify(paymentTxnMapper, never()).updateById(any());
        verify(orderMapper, never()).updateById(any());
        verify(auditMapper, never()).insert(any());
    }

    private String repeat(char value, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int index = 0; index < count; index++) {
            builder.append(value);
        }
        return builder.toString();
    }
}
