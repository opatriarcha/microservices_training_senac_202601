package com.education.courseservice.saga.event;

public record EnrollmentCompletedEvent(Long enrollmentId, Long studentId, Long courseId) {}
