package com.education.courseservice;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.client.StudentDTO;
import com.education.courseservice.model.Course;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.config.enabled=false",
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:testdb-course",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.cloud.openfeign.circuitbreaker.enabled=false"
})
class CourseControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private StudentClient studentClient;

    @Test
    void createGetDelete_course() throws Exception {
        Course course = new Course("Spring Boot 101", "Learn Spring Boot", 1L);

        // POST
        String response = mockMvc.perform(post("/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(course)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Spring Boot 101"))
                .andExpect(jsonPath("$.id").exists())
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        // GET by id
        mockMvc.perform(get("/courses/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Learn Spring Boot"));

        // DELETE
        mockMvc.perform(delete("/courses/{id}", id))
                .andExpect(status().isNoContent());

        // GET after delete
        mockMvc.perform(get("/courses/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void getAllCourses_returnsOk() throws Exception {
        mockMvc.perform(get("/courses"))
                .andExpect(status().isOk());
    }

    @Test
    void getCourseWithStudent_returnsCourseAndStudent() throws Exception {
        // Create a course first
        Course course = new Course("Cloud Computing", "Learn AWS", 10L);
        String response = mockMvc.perform(post("/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(course)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        when(studentClient.getStudent(anyLong()))
                .thenReturn(new StudentDTO(10L, "Bob", "bob@test.com", 25));

        mockMvc.perform(get("/courses/{id}/student", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.name").value("Bob"))
                .andExpect(jsonPath("$.course.title").value("Cloud Computing"));
    }
}
