package com.education.courseservice.saga.event;

public record EnrollmentCompensatedEvent(Long enrollmentId, Long studentId, Long courseId, String reason) {}
