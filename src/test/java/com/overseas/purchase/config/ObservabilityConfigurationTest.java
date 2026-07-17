package com.overseas.purchase.config;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;

class ObservabilityConfigurationTest {

    @Test
    void exposesOnlySanitizedHealthAndReadinessInformation() throws Exception {
        String pom = read("pom.xml");
        String application = read("src/main/resources/application.yml");

        assertThat(pom).contains("spring-boot-starter-actuator");
        assertThat(application)
                .contains("include: health")
                .contains("show-details: never")
                .contains("show-components: never")
                .contains("probes:")
                .contains("readiness:")
                .contains("readinessState,db,redis")
                .contains("enabled: ${PERFORMANCE_REDIS_ENABLED:false}");
    }

    @Test
    void deploymentChecksReadinessAndUsesRotatingPersistentLogs() throws Exception {
        String compose = read("deploy/docker-compose.yml");
        String workflow = read(".github/workflows/auto-deploy.yml");
        Path logback = Paths.get("src/main/resources/logback-spring.xml");

        assertThat(compose)
                .contains("healthcheck:")
                .contains("/api/actuator/health/readiness")
                .contains("/app/logs")
                .doesNotContain("> /app/backend.log 2>&1");
        assertThat(workflow).contains("/api/actuator/health/readiness");
        assertThat(Files.exists(logback)).isTrue();
        assertThat(read(logback.toString()))
                .contains("SizeAndTimeBasedRollingPolicy")
                .contains("<maxHistory>14</maxHistory>")
                .contains("<totalSizeCap>1GB</totalSizeCap>");
    }

    @Test
    void dynamicPaymentIsDefaultAndVerboseSdkLogsAreDisabled() throws Exception {
        String application = read("src/main/resources/application.yml");
        String compose = read("deploy/docker-compose.yml");
        String envExample = read("deploy/.env.example");

        assertThat(application)
                .contains("provider: ${PAYMENT_PROVIDER:ALIPAY}")
                .contains("com.alipay.api: OFF", "sdk.biz: OFF", "sdk.comm: OFF")
                .doesNotContain("payment-domain")
                .doesNotContain("payment.qrcode");
        assertThat(compose)
                .contains("PAYMENT_PROVIDER: ${PAYMENT_PROVIDER:-ALIPAY}")
                .doesNotContain("PAYMENT_DOMAIN");
        assertThat(envExample)
                .contains("PAYMENT_PROVIDER=ALIPAY")
                .doesNotContain("PAYMENT_DOMAIN");
        assertThat(Files.exists(Paths.get(
                "src/main/java/com/overseas/purchase/service/payment/LegacyQrPaymentProvider.java"))).isFalse();
    }

    private String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }
}
