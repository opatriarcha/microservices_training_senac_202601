package com.education.courseservice.saga.event;

public record EnrollmentCreatedEvent(Long enrollmentId, Long studentId, Long courseId) {}
