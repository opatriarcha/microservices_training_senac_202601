package com.education.courseservice.cqrs.query;

import com.education.courseservice.model.Course;
import com.education.courseservice.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * CQRS read side: handles all read-only queries for Course.
 * readOnly=true lets JPA skip dirty-checking and flushes — small but
 * consistent win on the hot read path.
 */
@Service
@Transactional(readOnly = true)
public class CourseQueryHandler {

    private final CourseRepository repository;

    public CourseQueryHandler(CourseRepository repository) {
        this.repository = repository;
    }

    public List<Course> handle(GetAllCoursesQuery query) {
        return repository.findAll();
    }

    public Course handle(GetCourseByIdQuery query) {
        return repository.findById(query.id())
                .orElseThrow(() -> new NoSuchElementException("Course not found: " + query.id()));
    }
}
