package com.overseas.purchase.service;

import com.overseas.purchase.mapper.OrderMapper;
import com.overseas.purchase.mapper.PaymentTxnMapper;
import com.overseas.purchase.service.payment.PaymentProviderFactory;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PaymentServicePublicTipTest {

    @Test
    void dynamicPaymentTipsAreSafeChineseCopy() {
        PaymentService service = new PaymentService(
                mock(OrderMapper.class), mock(PaymentTxnMapper.class),
                mock(OrderService.class), mock(PaymentProviderFactory.class));

        assertThat((String) ReflectionTestUtils.invokeMethod(service, "resolvePaymentTip", "ALIPAY"))
                .isEqualTo("请使用支付宝沙箱客户端扫描二维码完成支付");
        assertThat((String) ReflectionTestUtils.invokeMethod(service, "resolvePaymentTip", "WECHAT_NATIVE"))
                .isEqualTo("请使用微信扫描二维码完成支付");
        assertThat((String) ReflectionTestUtils.invokeMethod(service, "resolvePaymentTip", "UNKNOWN"))
                .isEqualTo("支付方式暂不可用，请稍后重试");
    }
}
