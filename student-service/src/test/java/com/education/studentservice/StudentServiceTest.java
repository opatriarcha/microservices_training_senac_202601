package com.education.studentservice;

import com.education.studentservice.model.Student;
import com.education.studentservice.repository.StudentRepository;
import com.education.studentservice.service.StudentService;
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
class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @InjectMocks
    private StudentService studentService;

    @Test
    void findAll_returnsAllStudents() {
        Student s1 = new Student("Alice", "alice@example.com", 20);
        Student s2 = new Student("Bob", "bob@example.com", 22);
        when(studentRepository.findAll()).thenReturn(List.of(s1, s2));

        List<Student> result = studentService.findAll();

        assertThat(result).hasSize(2);
        verify(studentRepository).findAll();
    }

    @Test
    void findById_returnsStudent_whenExists() {
        Student student = new Student("Alice", "alice@example.com", 20);
        student.setId(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        Optional<Student> result = studentService.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Alice");
    }

    @Test
    void findById_returnsEmpty_whenNotExists() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<Student> result = studentService.findById(99L);

        assertThat(result).isEmpty();
    }

    @Test
    void save_returnsPersistedStudent() {
        Student student = new Student("Charlie", "charlie@example.com", 25);
        Student saved = new Student("Charlie", "charlie@example.com", 25);
        saved.setId(1L);
        when(studentRepository.save(any(Student.class))).thenReturn(saved);

        Student result = studentService.save(student);

        assertThat(result.getId()).isEqualTo(1L);
        verify(studentRepository).save(student);
    }

    @Test
    void deleteById_callsRepository() {
        doNothing().when(studentRepository).deleteById(1L);

        studentService.deleteById(1L);

        verify(studentRepository).deleteById(1L);
    }
}
