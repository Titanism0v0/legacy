package com.overseas.purchase.service.payment;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class PaymentProviderFactory {

    private static final Set<String> ENABLED_CHANNELS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("ALIPAY", "WECHAT_NATIVE")));

    private final List<PaymentProvider> providers;

    @Value("${payment.provider:ALIPAY}")
    private String providerType;

    private volatile Map<String, PaymentProvider> providerMap;

    public PaymentProvider currentProvider() {
        String key = normalize(StringUtils.hasText(providerType) ? providerType : "ALIPAY");
        return requireExecutableProvider(key);
    }

    public PaymentProvider providerFor(String channel) {
        return requireExecutableProvider(normalize(channel));
    }

    private PaymentProvider requireExecutableProvider(String key) {
        if (!ENABLED_CHANNELS.contains(key)) {
            throw new IllegalStateException("Configured payment provider is unavailable");
        }
        PaymentProvider provider = getProviderMap().get(key);
        if (provider == null) {
            throw new IllegalStateException("Configured payment provider is unavailable");
        }
        return provider;
    }

    private String normalize(String channel) {
        return StringUtils.hasText(channel) ? channel.trim().toUpperCase(Locale.ROOT) : "";
    }

    private Map<String, PaymentProvider> getProviderMap() {
        if (providerMap != null) {
            return providerMap;
        }
        synchronized (this) {
            if (providerMap == null) {
                Map<String, PaymentProvider> map = new ConcurrentHashMap<>();
                for (PaymentProvider provider : providers) {
                    map.put(provider.channel().toUpperCase(Locale.ROOT), provider);
                }
                providerMap = map;
            }
            return providerMap;
        }
    }
}
