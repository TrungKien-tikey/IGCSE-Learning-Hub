package com.igcse.course.controller;

import com.igcse.course.entity.Course;
import com.igcse.course.repository.CourseRepository;
import com.igcse.course.repository.EnrollmentRepository;
import com.igcse.course.service.CourseService;
import com.igcse.course.util.JwtUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CourseController.class)
@AutoConfigureMockMvc(addFilters = false)
class CourseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CourseService courseService;
    @MockBean
    private JwtUtils jwtUtils;
    @MockBean
    private CourseRepository courseRepository;
    @MockBean
    private EnrollmentRepository enrollmentRepository;

    private Course course(long id, long teacherId) {
        Course course = new Course();
        course.setCourseId(id);
        course.setTeacherId(teacherId);
        course.setCreatedBy(teacherId);
        return course;
    }

    private void authenticatedAs(long userId, String role, String verificationStatus) {
        when(jwtUtils.validateToken("token")).thenReturn(true);
        when(jwtUtils.extractUserId("token")).thenReturn(userId);
        when(jwtUtils.extractRole("token")).thenReturn(role);
        when(jwtUtils.extractVerificationStatus("token")).thenReturn(verificationStatus);
    }

    @Test
    void createCourse_returns400WhenAuthorizationHeaderMissing() throws Exception {
        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Java\",\"price\":100}"))
                .andExpect(status().isBadRequest());

        verify(courseService, never()).createCourse(org.mockito.ArgumentMatchers.any(), anyLong());
    }

    @Test
    void createCourse_returns403WhenTeacherNotApproved() throws Exception {
        authenticatedAs(21L, "TEACHER", "PENDING");

        mockMvc.perform(post("/api/courses")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Java\",\"price\":100}"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("chưa được duyệt")));

        verify(courseService, never()).createCourse(org.mockito.ArgumentMatchers.any(), anyLong());
    }

    @Test
    void updateCourse_returns403WhenRequesterIsNotOwner() throws Exception {
        authenticatedAs(21L, "TEACHER", "APPROVED");
        when(courseRepository.findById(100L)).thenReturn(Optional.of(course(100L, 99L)));

        mockMvc.perform(put("/api/courses/100")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"New title\",\"price\":200}"))
                .andExpect(status().isForbidden());

        verify(courseService, never()).updateCourse(anyLong(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void approveCourse_returns403WhenRequesterIsStudent() throws Exception {
        when(jwtUtils.extractRole("token")).thenReturn("STUDENT");

        mockMvc.perform(put("/api/courses/100/approve")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isForbidden());

        verify(courseService, never()).approveCourse(anyLong());
    }

    @Test
    void deleteCourse_returns400WhenCourseHasEnrollment() throws Exception {
        authenticatedAs(21L, "TEACHER", "APPROVED");
        when(courseRepository.findById(100L)).thenReturn(Optional.of(course(100L, 21L)));
        when(courseService.deleteCourse(100L)).thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Không thể xóa khóa học do đã có học sinh đăng ký"));

        mockMvc.perform(delete("/api/courses/100")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void enrollCourse_returns400WhenCourseIsNotEnrollable() throws Exception {
        authenticatedAs(28L, "STUDENT", null);
        when(courseService.enrollCourse(100L, 28L)).thenReturn(false);

        mockMvc.perform(post("/api/courses/100/enroll")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers
                        .containsString("Bạn đã đăng ký khóa này rồi hoặc khóa học không tồn tại.")));
    }

    @Test
    void getCourseById_returns404WhenCourseDoesNotExist() throws Exception {
        authenticatedAs(28L, "STUDENT", null);
        when(courseService.getCourseById(100L, 28L, "STUDENT")).thenThrow(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy khóa học ID: 100"));

        mockMvc.perform(get("/api/courses/100")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void approveCourse_returns200WhenRequesterIsAdmin() throws Exception {
        when(jwtUtils.extractRole("token")).thenReturn("ADMIN");
        when(courseService.approveCourse(100L)).thenReturn(true);

        mockMvc.perform(put("/api/courses/100/approve")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(content().string("Duyệt thành công!"));
    }

    @Test
    void markLessonAsComplete_returns404WhenIdsAreOutOfRange() throws Exception {
        mockMvc.perform(post("/api/courses/0/lessons/10000001/complete")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound());

        verify(courseService, never()).markLessonAsComplete(anyLong(), anyLong(), anyLong());
    }
}
