package com.education.courseservice.controller;

import com.education.courseservice.model.Enrollment;
import com.education.courseservice.saga.EnrollmentSaga;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/enrollments")
public class EnrollmentController {

    private final EnrollmentSaga saga;

    public EnrollmentController(EnrollmentSaga saga) {
        this.saga = saga;
    }

    @PostMapping
    public ResponseEntity<Enrollment> enroll(@RequestBody EnrollRequest request) {
        Enrollment enrollment = saga.start(request.studentId(), request.courseId());
        return ResponseEntity.status(HttpStatus.CREATED).body(enrollment);
    }

    public record EnrollRequest(Long studentId, Long courseId) {}
}
