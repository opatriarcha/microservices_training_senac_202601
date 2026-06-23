package com.education.courseservice;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import com.education.courseservice.service.CourseService;
import com.education.courseservice.service.CourseWithStudentDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private StudentClient studentClient;

    @InjectMocks
    private CourseService courseService;

    @Test
    void findAll_returnsAllCourses() {
        Course c1 = new Course("Math 101", "Introduction to Math", 1L);
        Course c2 = new Course("History 101", "World History", 2L);
        when(courseRepository.findAll()).thenReturn(List.of(c1, c2));

        List<Course> result = courseService.findAll();

        assertThat(result).hasSize(2);
        verify(courseRepository).findAll();
    }

    @Test
    void save_returnsSavedCourse() {
        Course course = new Course("Physics 101", "Classical Physics", 1L);
        Course saved = new Course("Physics 101", "Classical Physics", 1L);
        saved.setId(1L);
        when(courseRepository.save(any(Course.class))).thenReturn(saved);

        Course result = courseService.save(course);

        assertThat(result.getId()).isEqualTo(1L);
        verify(courseRepository).save(course);
    }

    @Test
    void getCourseWithStudent_returnsStudentInfo() {
        Course course = new Course("Math 101", "Intro to Math", 5L);
        course.setId(1L);
        StudentDTO student = new StudentDTO(5L, "Alice", "alice@example.com", 20);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(studentClient.getStudent(5L)).thenReturn(student);

        Optional<CourseWithStudentDTO> result = courseService.getCourseWithStudent(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getStudent().getName()).isEqualTo("Alice");
        assertThat(result.get().getCourse().getTitle()).isEqualTo("Math 101");
    }

    @Test
    void getCourseWithStudent_fallback_returnsUnknownStudent() {
        Course course = new Course("Math 101", "Intro to Math", 99L);
        course.setId(1L);
        // Simulate fallback: StudentClient returns default DTO
        StudentDTO fallback = new StudentDTO(99L, "Unknown", "unknown@fallback.com", 0);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(studentClient.getStudent(99L)).thenReturn(fallback);

        Optional<CourseWithStudentDTO> result = courseService.getCourseWithStudent(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getStudent().getName()).isEqualTo("Unknown");
    }
}
