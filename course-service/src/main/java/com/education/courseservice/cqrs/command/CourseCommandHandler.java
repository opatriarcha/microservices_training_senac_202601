package com.education.courseservice.cqrs.command;

import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

/**
 * CQRS write side: handles all state-mutating commands for Course.
 * Controllers on the command side send commands here; this handler is
 * the only place allowed to call repository write methods.
 */
@Service
@Transactional
public class CourseCommandHandler {

    private final CourseRepository repository;

    public CourseCommandHandler(CourseRepository repository) {
        this.repository = repository;
    }

    public Course handle(CreateCourseCommand cmd) {
        Course course = new Course(cmd.title(), cmd.description(), cmd.studentId());
        return repository.save(course);
    }

    public Course handle(UpdateCourseCommand cmd) {
        Course course = repository.findById(cmd.id())
                .orElseThrow(() -> new NoSuchElementException("Course not found: " + cmd.id()));
        course.setTitle(cmd.title());
        course.setDescription(cmd.description());
        course.setStudentId(cmd.studentId());
        return repository.save(course);
    }

    public void handle(DeleteCourseCommand cmd) {
        if (!repository.existsById(cmd.id())) {
            throw new NoSuchElementException("Course not found: " + cmd.id());
        }
        repository.deleteById(cmd.id());
    }
}
