package com.education.courseservice.cqrs;

import com.education.courseservice.cqrs.command.CourseCommandHandler;
import com.education.courseservice.cqrs.command.CreateCourseCommand;
import com.education.courseservice.cqrs.command.DeleteCourseCommand;
import com.education.courseservice.cqrs.command.UpdateCourseCommand;
import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseCommandHandlerTest {

    @Mock
    private CourseRepository repository;

    @InjectMocks
    private CourseCommandHandler handler;

    @Test
    @DisplayName("CreateCourseCommand persists and returns the new course")
    void createCourse() {
        CreateCourseCommand cmd = new CreateCourseCommand("Java 101", "Intro to Java", 1L);
        Course saved = new Course("Java 101", "Intro to Java", 1L);
        when(repository.save(any(Course.class))).thenReturn(saved);

        Course result = handler.handle(cmd);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getTitle()).isEqualTo("Java 101");
        assertThat(result).isSameAs(saved);
    }

    @Test
    @DisplayName("UpdateCourseCommand mutates existing course fields")
    void updateCourse() {
        Course existing = new Course("Old Title", "Old Desc", 1L);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Course result = handler.handle(new UpdateCourseCommand(1L, "New Title", "New Desc", 2L));

        assertThat(result.getTitle()).isEqualTo("New Title");
        assertThat(result.getDescription()).isEqualTo("New Desc");
        assertThat(result.getStudentId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("UpdateCourseCommand throws when course not found")
    void updateCourseNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new UpdateCourseCommand(99L, "X", "Y", 1L)))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("DeleteCourseCommand deletes existing course")
    void deleteCourse() {
        when(repository.existsById(1L)).thenReturn(true);

        handler.handle(new DeleteCourseCommand(1L));

        verify(repository).deleteById(1L);
    }

    @Test
    @DisplayName("DeleteCourseCommand throws when course not found")
    void deleteCourseNotFound() {
        when(repository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> handler.handle(new DeleteCourseCommand(99L)))
                .isInstanceOf(NoSuchElementException.class);
        verify(repository, never()).deleteById(any());
    }
}
