package com.education.courseservice.saga;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;
import com.education.courseservice.model.EnrollmentStatus;
import com.education.courseservice.repository.CourseRepository;
import com.education.courseservice.repository.EnrollmentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.config.enabled=false",
        "resilience4j.circuitbreaker.instances.studentVerification.sliding-window-size=5",
        "resilience4j.circuitbreaker.instances.studentVerification.failure-rate-threshold=60"
})
class EnrollmentSagaIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired CourseRepository courseRepository;
    @Autowired EnrollmentRepository enrollmentRepository;
    @Autowired ObjectMapper objectMapper;
    @MockBean StudentClient studentClient;

    private Long savedCourseId;

    @BeforeEach
    void setUp() {
        enrollmentRepository.deleteAll();
        courseRepository.deleteAll();
        Course course = courseRepository.save(new Course("Saga Course", "Learn Sagas", 1L));
        savedCourseId = course.getId();
    }

    @Test
    @DisplayName("Successful saga: enrollment transitions PENDING → COMPLETED")
    void sagaCompletesWhenStudentExists() throws Exception {
        StudentDTO student = new StudentDTO(1L, "Alice", "alice@test.com", 22);
        when(studentClient.getStudent(anyLong())).thenReturn(student);

        MvcResult result = mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":1,\"courseId\":" + savedCourseId + "}"))
                .andExpect(status().isCreated())
                .andReturn();

        Long enrollmentId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();

        assertThat(enrollmentRepository.findById(enrollmentId))
                .isPresent()
                .hasValueSatisfying(e -> assertThat(e.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED));
    }

    @Test
    @DisplayName("Failed saga: enrollment transitions PENDING → COMPENSATED when student-service throws")
    void sagaCompensatesWhenStudentServiceFails() throws Exception {
        when(studentClient.getStudent(anyLong()))
                .thenThrow(new RuntimeException("student-service unavailable"));

        MvcResult result = mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":99,\"courseId\":" + savedCourseId + "}"))
                .andExpect(status().isCreated())
                .andReturn();

        Long enrollmentId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();

        assertThat(enrollmentRepository.findById(enrollmentId))
                .isPresent()
                .hasValueSatisfying(e -> assertThat(e.getStatus()).isEqualTo(EnrollmentStatus.COMPENSATED));
    }

    @Test
    @DisplayName("Saga returns 400 when course does not exist")
    void sagaRejects_whenCourseNotFound() throws Exception {
        mockMvc.perform(post("/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":1,\"courseId\":9999}"))
                .andExpect(status().isBadRequest()); // GlobalExceptionHandler maps IllegalArgumentException → 400
    }

    @Test
    @DisplayName("Multiple successful enrollments all reach COMPLETED status")
    void multipleEnrollmentsAllComplete() throws Exception {
        when(studentClient.getStudent(anyLong()))
                .thenReturn(new StudentDTO(1L, "Bob", "bob@test.com", 20));

        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(post("/enrollments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"studentId\":" + i + ",\"courseId\":" + savedCourseId + "}"))
                    .andExpect(status().isCreated());
        }

        long completed = enrollmentRepository.findByStatus(EnrollmentStatus.COMPLETED).size();
        assertThat(completed).isEqualTo(3);
    }
}
