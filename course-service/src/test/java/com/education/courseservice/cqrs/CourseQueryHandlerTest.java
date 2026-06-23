package com.education.courseservice.cqrs;

import com.education.courseservice.cqrs.query.CourseQueryHandler;
import com.education.courseservice.cqrs.query.GetAllCoursesQuery;
import com.education.courseservice.cqrs.query.GetCourseByIdQuery;
import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseQueryHandlerTest {

    @Mock
    private CourseRepository repository;

    @InjectMocks
    private CourseQueryHandler handler;

    @Test
    @DisplayName("GetAllCoursesQuery returns all courses from repository")
    void getAllCourses() {
        List<Course> courses = List.of(
                new Course("Course A", "Desc A", 1L),
                new Course("Course B", "Desc B", 2L));
        when(repository.findAll()).thenReturn(courses);

        List<Course> result = handler.handle(new GetAllCoursesQuery());

        assertThat(result).hasSize(2);
        verify(repository).findAll();
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("GetCourseByIdQuery returns the matching course")
    void getCourseById() {
        Course course = new Course("Spring Boot", "Learn SB", 1L);
        when(repository.findById(1L)).thenReturn(Optional.of(course));

        Course result = handler.handle(new GetCourseByIdQuery(1L));

        assertThat(result.getTitle()).isEqualTo("Spring Boot");
    }

    @Test
    @DisplayName("GetCourseByIdQuery throws NoSuchElementException for unknown id")
    void getCourseByIdNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new GetCourseByIdQuery(99L)))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("Query handler never calls repository write methods")
    void queryHandlerNeverWrites() {
        when(repository.findAll()).thenReturn(List.of());

        handler.handle(new GetAllCoursesQuery());

        verify(repository, never()).save(any());
        verify(repository, never()).deleteById(any());
    }
}
