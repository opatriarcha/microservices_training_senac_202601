package com.education.courseservice.saga.listener;

import com.education.courseservice.saga.event.EnrollmentCompensatedEvent;
import com.education.courseservice.saga.event.EnrollmentCompletedEvent;
import com.education.courseservice.saga.event.EnrollmentCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Listens to saga domain events.
 * In production these would trigger downstream actions (notifications,
 * audit logs, other service calls via message broker). Here they log
 * to illustrate the choreography pattern.
 */
@Component
public class EnrollmentEventListener {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentEventListener.class);

    @EventListener
    public void on(EnrollmentCreatedEvent event) {
        log.info("[EVENT] EnrollmentCreated — id={} student={} course={}",
                event.enrollmentId(), event.studentId(), event.courseId());
    }

    @EventListener
    public void on(EnrollmentCompletedEvent event) {
        log.info("[EVENT] EnrollmentCompleted — id={} student={} course={}",
                event.enrollmentId(), event.studentId(), event.courseId());
    }

    @EventListener
    public void on(EnrollmentCompensatedEvent event) {
        log.warn("[EVENT] EnrollmentCompensated — id={} reason={}",
                event.enrollmentId(), event.reason());
    }
}
