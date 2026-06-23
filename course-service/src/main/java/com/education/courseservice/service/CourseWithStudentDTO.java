package com.education.courseservice.service;

import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;

public class CourseWithStudentDTO {

    private Course course;
    private StudentDTO student;

    public CourseWithStudentDTO(Course course, StudentDTO student) {
        this.course = course;
        this.student = student;
    }

    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }

    public StudentDTO getStudent() { return student; }
    public void setStudent(StudentDTO student) { this.student = student; }
}
