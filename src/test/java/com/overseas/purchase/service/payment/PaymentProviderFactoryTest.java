package com.overseas.purchase.service.payment;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentProviderFactoryTest {

    @Test
    void unsupportedProviderNeverFallsBack() {
        PaymentProviderFactory factory = new PaymentProviderFactory(
                Collections.singletonList(provider("ALIPAY")));
        ReflectionTestUtils.setField(factory, "providerType", "LEGACY_QR");

        assertThatThrownBy(factory::currentProvider)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Configured payment provider is unavailable");
    }

    @Test
    void providerForLegacyHistoryDoesNotUseCurrentProvider() {
        PaymentProviderFactory factory = new PaymentProviderFactory(
                Collections.singletonList(provider("ALIPAY")));

        assertThatThrownBy(() -> factory.providerFor("LEGACY_QR"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Configured payment provider is unavailable");
    }

    private PaymentProvider provider(String channel) {
        PaymentProvider provider = mock(PaymentProvider.class);
        when(provider.channel()).thenReturn(channel);
        return provider;
    }
}
