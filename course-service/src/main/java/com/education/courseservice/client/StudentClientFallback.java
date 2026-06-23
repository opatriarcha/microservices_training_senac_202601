package com.education.courseservice.client;

import org.springframework.stereotype.Component;

@Component
public class StudentClientFallback implements StudentClient {

    @Override
    public StudentDTO getStudent(Long id) {
        return new StudentDTO(id, "Unknown", "unknown@fallback.com", 0);
    }
}
