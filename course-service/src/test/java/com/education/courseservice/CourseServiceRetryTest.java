package com.education.courseservice;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import com.education.courseservice.service.CourseService;
import com.education.courseservice.service.CourseWithStudentDTO;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the Resilience4j Retry pattern applied to StudentClient calls.
 *
 * These tests use RetryRegistry directly — no Spring context is loaded —
 * so they are fast and isolated from infrastructure concerns.
 */
@ExtendWith(MockitoExtension.class)
class CourseServiceRetryTest {

    @Mock
    private StudentClient studentClient;

    @Mock
    private CourseRepository courseRepository;

    private Retry retry;

    private static final Course SAMPLE_COURSE = new Course();
    private static final StudentDTO SAMPLE_STUDENT = new StudentDTO(1L, "Alice", "alice@test.com", 20);

    @BeforeEach
    void setUp() {
        SAMPLE_COURSE.setId(1L);
        SAMPLE_COURSE.setTitle("Cloud Computing");
        SAMPLE_COURSE.setDescription("Learn Spring Cloud");
        SAMPLE_COURSE.setStudentId(1L);

        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(10)) // fast in tests
                .retryExceptions(RuntimeException.class)
                .build();

        retry = RetryRegistry.of(config).retry("studentService");
    }

    @Test
    @DisplayName("Succeeds on first attempt — no retries needed")
    void succeedsOnFirstAttempt() {
        when(studentClient.getStudent(1L)).thenReturn(SAMPLE_STUDENT);

        Supplier<StudentDTO> supplier = Retry.decorateSupplier(retry, () -> studentClient.getStudent(1L));
        StudentDTO result = supplier.get();

        assertThat(result.getName()).isEqualTo("Alice");
        verify(studentClient, times(1)).getStudent(1L);
    }

    @Test
    @DisplayName("Retries twice on transient failure then succeeds on third attempt")
    void retriesThenSucceeds() {
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("timeout"))
                .thenThrow(new RuntimeException("timeout"))
                .thenReturn(SAMPLE_STUDENT);

        Supplier<StudentDTO> supplier = Retry.decorateSupplier(retry, () -> studentClient.getStudent(1L));
        StudentDTO result = supplier.get();

        assertThat(result.getName()).isEqualTo("Alice");
        // Called 3 times: 2 failures + 1 success
        verify(studentClient, times(3)).getStudent(1L);
    }

    @Test
    @DisplayName("Exhausts all attempts and propagates exception")
    void exhaustsAllAttempts() {
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("service down"));

        Supplier<StudentDTO> supplier = Retry.decorateSupplier(retry, () -> studentClient.getStudent(1L));

        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, supplier::get);
        // All 3 attempts were made
        verify(studentClient, times(3)).getStudent(anyLong());
    }

    @Test
    @DisplayName("Retry metrics record a successful-with-retry call after one failure")
    void retryMetricsAreRecorded() {
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("timeout"))
                .thenReturn(SAMPLE_STUDENT);

        Supplier<StudentDTO> supplier = Retry.decorateSupplier(retry, () -> studentClient.getStudent(1L));
        supplier.get();

        Retry.Metrics metrics = retry.getMetrics();
        // Call succeeded on retry — counted as "successful with retry attempt"
        assertThat(metrics.getNumberOfSuccessfulCallsWithRetryAttempt()).isEqualTo(1);
        // No call failed after exhausting all retries
        assertThat(metrics.getNumberOfFailedCallsWithoutRetryAttempt()).isZero();
    }

    @Test
    @DisplayName("Fallback returns placeholder student after all retries exhausted")
    void fallbackReturnedWhenAllRetriesExhausted() {
        when(courseRepository.findById(1L)).thenReturn(Optional.of(SAMPLE_COURSE));
        // studentClient is NOT called by the fallback method — no stub needed

        CourseService service = new CourseService(courseRepository, studentClient);
        Optional<CourseWithStudentDTO> result = service.getCourseWithStudentFallback(1L, new RuntimeException("student-service down"));

        assertThat(result).isPresent();
        assertThat(result.get().getStudent().getName()).isEqualTo("Unavailable");
        assertThat(result.get().getStudent().getEmail()).isEqualTo("N/A");
    }
}
