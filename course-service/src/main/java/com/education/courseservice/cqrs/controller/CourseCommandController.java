package com.education.courseservice.cqrs.controller;

import com.education.courseservice.cqrs.command.CourseCommandHandler;
import com.education.courseservice.cqrs.command.CreateCourseCommand;
import com.education.courseservice.cqrs.command.DeleteCourseCommand;
import com.education.courseservice.cqrs.command.UpdateCourseCommand;
import com.education.courseservice.model.Course;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Command side of CQRS: all endpoints here mutate state.
 * Routes to CourseCommandHandler — never reads directly from the repository.
 */
@RestController
@RequestMapping("/courses/commands")
public class CourseCommandController {

    private final CourseCommandHandler handler;

    public CourseCommandController(CourseCommandHandler handler) {
        this.handler = handler;
    }

    @PostMapping
    public ResponseEntity<Course> create(@RequestBody CreateCourseCommand cmd) {
        return ResponseEntity.status(HttpStatus.CREATED).body(handler.handle(cmd));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Course> update(@PathVariable Long id, @RequestBody UpdateCourseCommand cmd) {
        UpdateCourseCommand withId = new UpdateCourseCommand(id, cmd.title(), cmd.description(), cmd.studentId());
        return ResponseEntity.ok(handler.handle(withId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        handler.handle(new DeleteCourseCommand(id));
        return ResponseEntity.noContent().build();
    }
}
