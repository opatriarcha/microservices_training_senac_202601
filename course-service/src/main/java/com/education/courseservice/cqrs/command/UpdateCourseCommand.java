package com.education.courseservice.cqrs.command;

public record UpdateCourseCommand(Long id, String title, String description, Long studentId) {}
