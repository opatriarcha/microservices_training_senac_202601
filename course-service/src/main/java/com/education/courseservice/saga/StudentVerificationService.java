package com.education.courseservice.saga;

import com.education.courseservice.client.StudentClient;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Service;

/**
 * Isolated component for the student-verification step of the enrollment saga.
 *
 * Extracting @CircuitBreaker to its own @Service is required because Spring AOP
 * cannot intercept annotations on self-invocations (calls from the same bean).
 * EnrollmentSaga injects this bean so the CB proxy is always used.
 */
@Service
public class StudentVerificationService {

    private final StudentClient studentClient;

    public StudentVerificationService(StudentClient studentClient) {
        this.studentClient = studentClient;
    }

    @CircuitBreaker(name = "studentVerification", fallbackMethod = "fallback")
    public boolean verify(Long studentId) {
        studentClient.getStudent(studentId);
        return true;
    }

    // Called when circuit is OPEN or the call throws after exhausting the CB window
    public boolean fallback(Long studentId, Exception ex) {
        return false;
    }
}
