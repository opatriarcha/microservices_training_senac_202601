package com.education.courseservice.model;

public enum EnrollmentStatus {
    /** Saga started — student verification pending. */
    PENDING,
    /** All saga steps completed successfully. */
    COMPLETED,
    /** Student verification failed — compensating transaction executed. */
    COMPENSATED
}
