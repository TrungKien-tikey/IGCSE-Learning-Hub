package com.igcse.course.listener;

import com.igcse.course.event.CourseEnrollmentEvent;
import com.igcse.course.service.CourseService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentListenerTest {

    @Mock
    private CourseService courseService;

    @InjectMocks
    private PaymentListener paymentListener;

    private CourseEnrollmentEvent event() {
        return CourseEnrollmentEvent.builder()
                .studentId(28L)
                .courseId(100L)
                .build();
    }

    @Test
    void handleCourseEnrollment_enrollsStudentFromEvent() {
        when(courseService.enrollCourse(100L, 28L)).thenReturn(true);

        paymentListener.handleCourseEnrollment(event());

        verify(courseService).enrollCourse(100L, 28L);
    }

    @Test
    void handleCourseEnrollment_doesNotThrowWhenAlreadyEnrolled() {
        when(courseService.enrollCourse(100L, 28L)).thenReturn(false);

        paymentListener.handleCourseEnrollment(event());

        verify(courseService).enrollCourse(100L, 28L);
    }

    @Test
    void handleCourseEnrollment_rethrowsToTriggerRetry() {
        when(courseService.enrollCourse(100L, 28L)).thenThrow(new RuntimeException("db down"));

        assertThrows(RuntimeException.class, () -> paymentListener.handleCourseEnrollment(event()));
    }
}
