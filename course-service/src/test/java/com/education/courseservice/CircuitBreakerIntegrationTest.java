package com.education.courseservice;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.saga.StudentVerificationService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * Integration tests for the Resilience4j Circuit Breaker on StudentVerificationService.
 * The full Spring context is loaded so @CircuitBreaker AOP is active.
 * StudentClient is mocked to simulate failures without needing student-service running.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.config.enabled=false",
        // Small window: 4 calls, opens at 50% failure rate
        "resilience4j.circuitbreaker.instances.studentVerification.sliding-window-size=4",
        "resilience4j.circuitbreaker.instances.studentVerification.failure-rate-threshold=50",
        "resilience4j.circuitbreaker.instances.studentVerification.wait-duration-in-open-state=60s"
})
class CircuitBreakerIntegrationTest {

    @Autowired
    private StudentVerificationService verificationService;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockBean
    private StudentClient studentClient;

    @BeforeEach
    void setUp() {
        circuitBreakerRegistry.circuitBreaker("studentVerification").reset();
    }

    @Test
    @DisplayName("Circuit breaker starts in CLOSED state")
    void circuitBreakerInitiallyClosed() {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("studentVerification");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("Successful calls keep the circuit breaker CLOSED")
    void successfulCallsKeepCbClosed() {
        when(studentClient.getStudent(anyLong()))
                .thenReturn(new StudentDTO(1L, "Alice", "alice@test.com", 20));

        for (int i = 0; i < 6; i++) {
            boolean result = verificationService.verify(1L);
            assertThat(result).isTrue();
        }

        assertThat(circuitBreakerRegistry.circuitBreaker("studentVerification").getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("Fallback returns false when student-service throws")
    void fallbackReturnsFalseOnException() {
        when(studentClient.getStudent(anyLong())).thenThrow(new RuntimeException("timeout"));

        boolean result = verificationService.verify(1L);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Circuit breaker opens after failure threshold is reached")
    void circuitBreakerOpensAfterThreshold() {
        when(studentClient.getStudent(anyLong())).thenThrow(new RuntimeException("down"));

        // Fill the sliding window (4 calls) — 100% failure rate, exceeds 50% threshold
        for (int i = 0; i < 4; i++) {
            verificationService.verify(1L);
        }

        assertThat(circuitBreakerRegistry.circuitBreaker("studentVerification").getState())
                .isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    @DisplayName("Fallback is invoked immediately when circuit is OPEN (short-circuit)")
    void fallbackInvokedImmediatelyWhenCircuitOpen() {
        // Force the CB to OPEN state directly — avoids relying on threshold math
        // across shared Spring context state
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("studentVerification");
        cb.transitionToOpenState();
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // studentClient should NOT be reached — CB short-circuits to fallback
        boolean result = verificationService.verify(1L);

        // Fallback returns false when CB is open
        assertThat(result).isFalse();
    }
}
