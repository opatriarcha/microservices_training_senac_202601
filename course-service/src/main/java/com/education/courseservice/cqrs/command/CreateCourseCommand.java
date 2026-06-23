package com.education.courseservice.cqrs.command;

public record CreateCourseCommand(String title, String description, Long studentId) {}
