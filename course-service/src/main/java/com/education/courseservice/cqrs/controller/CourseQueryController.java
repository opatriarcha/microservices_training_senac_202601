package com.education.courseservice.cqrs.controller;

import com.education.courseservice.cqrs.query.CourseQueryHandler;
import com.education.courseservice.cqrs.query.GetAllCoursesQuery;
import com.education.courseservice.cqrs.query.GetCourseByIdQuery;
import com.education.courseservice.model.Course;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Query side of CQRS: all endpoints here are read-only.
 * Routes to CourseQueryHandler — never writes to the repository.
 */
@RestController
@RequestMapping("/courses/queries")
public class CourseQueryController {

    private final CourseQueryHandler handler;

    public CourseQueryController(CourseQueryHandler handler) {
        this.handler = handler;
    }

    @GetMapping
    public List<Course> getAll() {
        return handler.handle(new GetAllCoursesQuery());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Course> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(handler.handle(new GetCourseByIdQuery(id)));
        } catch (java.util.NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
