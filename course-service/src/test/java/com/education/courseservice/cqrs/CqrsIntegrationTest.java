package com.education.courseservice.cqrs;

import com.education.courseservice.client.StudentClient;
import com.education.courseservice.repository.CourseRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.config.enabled=false"
})
class CqrsIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired CourseRepository courseRepository;
    @Autowired ObjectMapper objectMapper;
    @MockBean StudentClient studentClient;

    @BeforeEach
    void setUp() {
        courseRepository.deleteAll();
    }

    // --- Command side ---

    @Test
    @DisplayName("POST /courses/commands creates a course (command side)")
    void createCourseViaCommand() throws Exception {
        mockMvc.perform(post("/courses/commands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Cloud 101","description":"Intro","studentId":1}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Cloud 101"));
    }

    @Test
    @DisplayName("PUT /courses/commands/{id} updates an existing course")
    void updateCourseViaCommand() throws Exception {
        MvcResult created = mockMvc.perform(post("/courses/commands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Old","description":"Old","studentId":1}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/courses/commands/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"New","description":"Updated","studentId":2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New"))
                .andExpect(jsonPath("$.studentId").value(2));
    }

    @Test
    @DisplayName("DELETE /courses/commands/{id} removes the course")
    void deleteCourseViaCommand() throws Exception {
        MvcResult created = mockMvc.perform(post("/courses/commands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"To Delete","description":"...","studentId":1}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/courses/commands/" + id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/courses/queries/" + id))
                .andExpect(status().isNotFound());
    }

    // --- Query side ---

    @Test
    @DisplayName("GET /courses/queries returns all courses (query side)")
    void getAllCoursesViaQuery() throws Exception {
        mockMvc.perform(post("/courses/commands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"A","description":"desc","studentId":1}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/courses/queries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("GET /courses/queries/{id} returns 404 for unknown course")
    void getCourseByIdNotFound() throws Exception {
        mockMvc.perform(get("/courses/queries/9999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Command and query sides share the same data store")
    void commandAndQueryShareState() throws Exception {
        MvcResult created = mockMvc.perform(post("/courses/commands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"CQRS Demo","description":"shared store","studentId":5}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/courses/queries/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("CQRS Demo"));
    }
}
