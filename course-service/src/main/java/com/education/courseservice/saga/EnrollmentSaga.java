package com.education.courseservice.saga;

import com.education.courseservice.model.Enrollment;
import com.education.courseservice.model.EnrollmentStatus;
import com.education.courseservice.repository.CourseRepository;
import com.education.courseservice.repository.EnrollmentRepository;
import com.education.courseservice.saga.event.EnrollmentCompensatedEvent;
import com.education.courseservice.saga.event.EnrollmentCompletedEvent;
import com.education.courseservice.saga.event.EnrollmentCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Choreography-based Saga that enrolls a student in a course.
 *
 * Steps:
 *   1. Persist enrollment as PENDING.
 *   2. Verify student exists via StudentVerificationService (which holds
 *      the @CircuitBreaker — kept in a separate bean to avoid AOP self-invocation).
 *   3a. Success  → mark COMPLETED, publish EnrollmentCompletedEvent.
 *   3b. Failure  → compensate: mark COMPENSATED, publish EnrollmentCompensatedEvent.
 *
 * In production the domain events would be published to a message broker
 * (Kafka / RabbitMQ). Here Spring ApplicationEvents are used to keep the
 * project self-contained for educational purposes.
 */
@Service
public class EnrollmentSaga {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentSaga.class);

    private final EnrollmentRepository enrollmentRepository;
    private final CourseRepository courseRepository;
    private final StudentVerificationService verificationService;
    private final ApplicationEventPublisher eventPublisher;

    public EnrollmentSaga(EnrollmentRepository enrollmentRepository,
                          CourseRepository courseRepository,
                          StudentVerificationService verificationService,
                          ApplicationEventPublisher eventPublisher) {
        this.enrollmentRepository = enrollmentRepository;
        this.courseRepository = courseRepository;
        this.verificationService = verificationService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Enrollment start(Long studentId, Long courseId) {
        courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("Course not found: " + courseId));

        // Step 1: persist as PENDING
        Enrollment enrollment = enrollmentRepository.save(
                new Enrollment(studentId, courseId, EnrollmentStatus.PENDING));
        log.info("Saga started: enrollment {} PENDING", enrollment.getId());
        eventPublisher.publishEvent(
                new EnrollmentCreatedEvent(enrollment.getId(), studentId, courseId));

        // Step 2: verify student (CB lives in verificationService to avoid self-invocation)
        boolean studentExists = verificationService.verify(studentId);

        // Step 3a / 3b: complete or compensate
        if (studentExists) {
            enrollment.setStatus(EnrollmentStatus.COMPLETED);
            enrollmentRepository.save(enrollment);
            log.info("Saga completed: enrollment {} COMPLETED", enrollment.getId());
            eventPublisher.publishEvent(
                    new EnrollmentCompletedEvent(enrollment.getId(), studentId, courseId));
        } else {
            enrollment.setStatus(EnrollmentStatus.COMPENSATED);
            enrollmentRepository.save(enrollment);
            log.warn("Saga compensated: enrollment {} COMPENSATED — student verification failed", enrollment.getId());
            eventPublisher.publishEvent(
                    new EnrollmentCompensatedEvent(enrollment.getId(), studentId, courseId,
                            "student verification failed"));
        }

        return enrollment;
    }
}
