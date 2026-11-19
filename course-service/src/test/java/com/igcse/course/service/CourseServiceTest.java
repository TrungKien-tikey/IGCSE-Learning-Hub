package com.igcse.course.service;

import com.igcse.course.client.PaymentClient;
import com.igcse.course.entity.Course;
import com.igcse.course.entity.Enrollment;
import com.igcse.course.entity.Lesson;
import com.igcse.course.entity.LessonProgress;
import com.igcse.course.repository.CourseRepository;
import com.igcse.course.repository.EnrollmentRepository;
import com.igcse.course.repository.LessonProgressRepository;
import com.igcse.course.repository.LessonRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private LessonRepository lessonRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private LessonProgressRepository lessonProgressRepository;
    @Mock
    private PaymentClient paymentClient;

    @InjectMocks
    private CourseService courseService;

    private Course course(long id, long teacherId, boolean active) {
        Course course = new Course();
        course.setCourseId(id);
        course.setTeacherId(teacherId);
        course.setCreatedBy(teacherId);
        course.setActive(active);
        return course;
    }

    private Lesson lesson(long lessonId, long courseId) {
        Lesson lesson = new Lesson();
        lesson.setLessonId(lessonId);
        lesson.setCourse(course(courseId, 21L, true));
        return lesson;
    }

    @Test
    void createCourse_rejectsBlankTitle() {
        Course request = new Course();
        request.setTitle("   ");

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> courseService.createCourse(request, 21L));

        assertEquals("Tên khóa học không được để trống!", ex.getMessage());
        verify(courseRepository, never()).save(any());
    }

    @Test
    void createCourse_rejectsNegativePrice() {
        Course request = new Course();
        request.setTitle("Java cơ bản");
        request.setPrice(-1.0);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> courseService.createCourse(request, 21L));

        assertEquals("Giá khóa học không được nhỏ hơn 0!", ex.getMessage());
        verify(courseRepository, never()).save(any());
    }

    @Test
    void createCourse_failsWhenTeacherHasNoSlot() {
        Course request = new Course();
        request.setTitle("Java cơ bản");
        request.setPrice(100.0);
        when(paymentClient.useSlot(21L)).thenReturn(false);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> courseService.createCourse(request, 21L));

        assertTrue(ex.getMessage().contains("không còn suất học"));
        verify(courseRepository, never()).save(any());
    }

    @Test
    void createCourse_setsOwnerAndPendingStatusOnSuccess() {
        Course request = new Course();
        request.setTitle("Java cơ bản");
        request.setPrice(100.0);
        when(paymentClient.useSlot(21L)).thenReturn(true);
        when(courseRepository.save(any(Course.class))).thenAnswer(inv -> inv.getArgument(0));

        Course saved = courseService.createCourse(request, 21L);

        assertEquals(21L, saved.getTeacherId());
        assertEquals(21L, saved.getCreatedBy());
        assertFalse(saved.isActive());
        assertEquals("PENDING", saved.getStatus());
        verify(paymentClient).useSlot(21L);
    }

    @Test
    void deleteCourse_rejectsCourseWithEnrollment() {
        when(courseRepository.findById(100L)).thenReturn(Optional.of(course(100L, 21L, true)));
        when(enrollmentRepository.existsByCourseCourseId(100L)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> courseService.deleteCourse(100L));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(courseRepository, never()).deleteById(anyLong());
        verify(paymentClient, never()).returnSlot(anyLong());
    }

    @Test
    void deleteCourse_returnsSlotWhenSuccessful() {
        when(courseRepository.findById(100L)).thenReturn(Optional.of(course(100L, 21L, true)));
        when(enrollmentRepository.existsByCourseCourseId(100L)).thenReturn(false);

        boolean deleted = courseService.deleteCourse(100L);

        assertTrue(deleted);
        verify(courseRepository).deleteById(100L);
        verify(paymentClient).returnSlot(21L);
    }

    @Test
    void deleteCourse_returnsFalseWhenMissing() {
        when(courseRepository.findById(100L)).thenReturn(Optional.empty());

        assertFalse(courseService.deleteCourse(100L));
        verify(courseRepository, never()).deleteById(anyLong());
    }

    @Test
    void enrollCourse_returnsFalseWhenAlreadyEnrolled() {
        when(enrollmentRepository.existsByCourseCourseIdAndUserId(100L, 28L)).thenReturn(true);

        assertFalse(courseService.enrollCourse(100L, 28L));
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void enrollCourse_returnsFalseWhenCourseIsInactive() {
        when(enrollmentRepository.existsByCourseCourseIdAndUserId(100L, 28L)).thenReturn(false);
        when(courseRepository.findById(100L)).thenReturn(Optional.of(course(100L, 21L, false)));

        assertFalse(courseService.enrollCourse(100L, 28L));
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void enrollCourse_savesEnrollmentWhenCourseIsActive() {
        when(enrollmentRepository.existsByCourseCourseIdAndUserId(100L, 28L)).thenReturn(false);
        when(courseRepository.findById(100L)).thenReturn(Optional.of(course(100L, 21L, true)));

        assertTrue(courseService.enrollCourse(100L, 28L));

        ArgumentCaptor<Enrollment> captor = ArgumentCaptor.forClass(Enrollment.class);
        verify(enrollmentRepository).save(captor.capture());
        assertEquals(28L, captor.getValue().getUserId());
        assertEquals(100L, captor.getValue().getCourse().getCourseId());
    }

    @Test
    void markLessonAsComplete_rejectsLessonFromAnotherCourse() {
        when(lessonRepository.findById(5L)).thenReturn(Optional.of(lesson(5L, 200L)));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> courseService.markLessonAsComplete(28L, 100L, 5L));

        assertEquals("Bài học không thuộc khóa học này", ex.getMessage());
        verify(lessonProgressRepository, never()).save(any());
    }

    @Test
    void markLessonAsComplete_rejectsStudentNotEnrolled() {
        when(lessonRepository.findById(5L)).thenReturn(Optional.of(lesson(5L, 100L)));
        when(enrollmentRepository.existsByCourseCourseIdAndUserId(100L, 28L)).thenReturn(false);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> courseService.markLessonAsComplete(28L, 100L, 5L));

        assertEquals("Bạn chưa đăng ký khóa học này!", ex.getMessage());
        verify(lessonProgressRepository, never()).save(any());
    }

    @Test
    void markLessonAsComplete_createsProgressForEnrolledStudent() {
        when(lessonRepository.findById(5L)).thenReturn(Optional.of(lesson(5L, 100L)));
        when(enrollmentRepository.existsByCourseCourseIdAndUserId(100L, 28L)).thenReturn(true);
        when(lessonProgressRepository.findByUserIdAndLessonId(28L, 5L)).thenReturn(Optional.empty());

        courseService.markLessonAsComplete(28L, 100L, 5L);

        ArgumentCaptor<LessonProgress> captor = ArgumentCaptor.forClass(LessonProgress.class);
        verify(lessonProgressRepository).save(captor.capture());
        LessonProgress saved = captor.getValue();
        assertEquals(28L, saved.getUserId());
        assertEquals(5L, saved.getLessonId());
        assertEquals(100L, saved.getCourseId());
        assertTrue(saved.isCompleted());
    }

    @Test
    void getCourseProgress_returnsZeroWhenCourseHasNoLessons() {
        when(lessonRepository.countByCourseCourseId(100L)).thenReturn(0L);

        double progress = courseService.getCourseProgress(28L, 100L);

        assertEquals(0.0, progress);
        verify(lessonProgressRepository, never())
                .countByUserIdAndCourseIdAndIsCompleted(anyLong(), anyLong(), anyBoolean());
    }

    @Test
    void getCourseProgress_returnsPercentageOfCompletedLessons() {
        when(lessonRepository.countByCourseCourseId(100L)).thenReturn(4L);
        when(lessonProgressRepository.countByUserIdAndCourseIdAndIsCompleted(28L, 100L, true))
                .thenReturn(2L);

        assertEquals(50.0, courseService.getCourseProgress(28L, 100L));
    }
}
