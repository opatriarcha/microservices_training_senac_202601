package com.education.courseservice.saga;

import com.education.courseservice.model.Course;
import com.education.courseservice.model.Enrollment;
import com.education.courseservice.model.EnrollmentStatus;
import com.education.courseservice.repository.CourseRepository;
import com.education.courseservice.repository.EnrollmentRepository;
import com.education.courseservice.saga.event.EnrollmentCompensatedEvent;
import com.education.courseservice.saga.event.EnrollmentCompletedEvent;
import com.education.courseservice.saga.event.EnrollmentCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Unit tests for EnrollmentSaga logic.
 * StudentVerificationService is mocked so @CircuitBreaker AOP is not needed.
 */
@ExtendWith(MockitoExtension.class)
// LENIENT: setUp stubs courseRepository for id=10 which not every test uses
@MockitoSettings(strictness = Strictness.LENIENT)
class EnrollmentSagaTest {

    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private StudentVerificationService verificationService;
    @Mock private ApplicationEventPublisher eventPublisher;

    private EnrollmentSaga saga;
    private Course course;

    @BeforeEach
    void setUp() {
        saga = new EnrollmentSaga(enrollmentRepository, courseRepository, verificationService, eventPublisher);

        course = new Course("Test Course", "Desc", 1L);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(enrollmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Saga completes when student verification returns true")
    void sagaCompletesOnSuccessfulVerification() {
        when(verificationService.verify(1L)).thenReturn(true);

        Enrollment result = saga.start(1L, 10L);

        assertThat(result.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues().get(0)).isInstanceOf(EnrollmentCreatedEvent.class);
        assertThat(captor.getAllValues().get(1)).isInstanceOf(EnrollmentCompletedEvent.class);
    }

    @Test
    @DisplayName("Saga compensates when student verification returns false (CB fallback)")
    void sagaCompensatesOnFailedVerification() {
        when(verificationService.verify(99L)).thenReturn(false);

        Enrollment result = saga.start(99L, 10L);

        assertThat(result.getStatus()).isEqualTo(EnrollmentStatus.COMPENSATED);
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues().get(1)).isInstanceOf(EnrollmentCompensatedEvent.class);
    }

    @Test
    @DisplayName("Saga throws when course does not exist")
    void sagaThrowsForUnknownCourse() {
        when(courseRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> saga.start(1L, 999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("999");

        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("EnrollmentCreatedEvent is always published when saga starts")
    void createdEventAlwaysPublished() {
        when(verificationService.verify(anyLong())).thenReturn(true);

        saga.start(1L, 10L);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());
        assertThat(captor.getAllValues())
                .anyMatch(e -> e instanceof EnrollmentCreatedEvent);
    }
}
