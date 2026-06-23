package com.education.courseservice;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import com.education.courseservice.service.CourseService;
import com.education.courseservice.service.CourseWithStudentDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Integration tests for the @Retry annotation on CourseService.
 *
 * The full Spring context is loaded so AOP proxies are active and
 * the Resilience4j RetryAspect actually intercepts the calls.
 * StudentClient is replaced with a MockBean to simulate failures.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.config.enabled=false",
        // Speed up retries in tests
        "resilience4j.retry.instances.studentService.wait-duration=10ms",
        "resilience4j.retry.instances.studentService.max-attempts=3"
})
class CourseRetryIntegrationTest {

    @Autowired
    private CourseService courseService;

    @Autowired
    private CourseRepository courseRepository;

    @MockBean
    private StudentClient studentClient;

    private Course savedCourse;

    @BeforeEach
    void setUp() {
        courseRepository.deleteAll();

        Course course = new Course();
        course.setTitle("Microservices");
        course.setDescription("Spring Cloud patterns");
        course.setStudentId(10L);
        savedCourse = courseRepository.save(course);
    }

    @Test
    @DisplayName("Succeeds immediately when student-service responds on first call")
    void noRetryNeededWhenServiceIsUp() {
        StudentDTO student = new StudentDTO(10L, "Bob", "bob@test.com", 22);
        when(studentClient.getStudent(10L)).thenReturn(student);

        Optional<CourseWithStudentDTO> result = courseService.getCourseWithStudent(savedCourse.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getStudent().getName()).isEqualTo("Bob");
        verify(studentClient, times(1)).getStudent(10L);
    }

    @Test
    @DisplayName("Retries on transient failure and succeeds on the second attempt")
    void retrySucceedsOnSecondAttempt() {
        StudentDTO student = new StudentDTO(10L, "Carol", "carol@test.com", 25);
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("transient error"))
                .thenReturn(student);

        Optional<CourseWithStudentDTO> result = courseService.getCourseWithStudent(savedCourse.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getStudent().getName()).isEqualTo("Carol");
        // First call fails, second succeeds
        verify(studentClient, times(2)).getStudent(anyLong());
    }

    @Test
    @DisplayName("Fallback is returned after all retry attempts are exhausted")
    void fallbackReturnedAfterAllRetriesExhausted() {
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("student-service permanently down"));

        Optional<CourseWithStudentDTO> result = courseService.getCourseWithStudent(savedCourse.getId());

        // Fallback: course is returned with placeholder student
        assertThat(result).isPresent();
        assertThat(result.get().getStudent().getName()).isEqualTo("Unavailable");
        assertThat(result.get().getStudent().getEmail()).isEqualTo("N/A");
        // All 3 attempts were made before fallback
        verify(studentClient, times(3)).getStudent(anyLong());
    }

    @Test
    @DisplayName("Fallback preserves course data even when student is unavailable")
    void fallbackPreservesCourseData() {
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("timeout"));

        Optional<CourseWithStudentDTO> result = courseService.getCourseWithStudent(savedCourse.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getCourse().getTitle()).isEqualTo("Microservices");
        assertThat(result.get().getStudent().getName()).isEqualTo("Unavailable");
    }
}
