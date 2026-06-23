package com.education.courseservice.service;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final StudentClient studentClient;

    public CourseService(CourseRepository courseRepository, StudentClient studentClient) {
        this.courseRepository = courseRepository;
        this.studentClient = studentClient;
    }

    public List<Course> findAll() {
        return courseRepository.findAll();
    }

    public Optional<Course> findById(Long id) {
        return courseRepository.findById(id);
    }

    public Course save(Course course) {
        return courseRepository.save(course);
    }

    public void deleteById(Long id) {
        courseRepository.deleteById(id);
    }

    // @Retry retries up to max-attempts before falling back.
    // Sits in front of the Feign circuit breaker: transient failures are
    // retried here; if all attempts fail the fallback returns a degraded response.
    @Retry(name = "studentService", fallbackMethod = "getCourseWithStudentFallback")
    public Optional<CourseWithStudentDTO> getCourseWithStudent(Long courseId) {
        return courseRepository.findById(courseId).map(course -> {
            StudentDTO student = studentClient.getStudent(course.getStudentId());
            return new CourseWithStudentDTO(course, student);
        });
    }

    // Fallback invoked after all retry attempts are exhausted.
    // Returns the course with a placeholder student so the caller still gets data.
    public Optional<CourseWithStudentDTO> getCourseWithStudentFallback(Long courseId, Exception ex) {
        return courseRepository.findById(courseId).map(course -> {
            StudentDTO placeholder = new StudentDTO(course.getStudentId(), "Unavailable", "N/A", 0);
            return new CourseWithStudentDTO(course, placeholder);
        });
    }
}
