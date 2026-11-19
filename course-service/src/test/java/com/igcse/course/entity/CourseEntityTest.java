package com.igcse.course.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class CourseEntityTest {

    @Test
    void updateCourse_updatesOnlyProvidedFields() {
        Course course = new Course();
        course.setTitle("Old title");
        course.setDescription("Old description");
        course.setPrice(100.0);
        course.setDuration("10h");

        course.updateCourse("New title", null, null, null);

        assertEquals("New title", course.getTitle());
        assertEquals("Old description", course.getDescription());
        assertEquals(100.0, course.getPrice());
        assertEquals("10h", course.getDuration());
    }

    @Test
    void updateCourse_ignoresBlankTitleAndDuration() {
        Course course = new Course();
        course.setTitle("Old title");
        course.setDuration("10h");

        course.updateCourse("", "New description", 200.0, "");

        assertEquals("Old title", course.getTitle());
        assertEquals("New description", course.getDescription());
        assertEquals(200.0, course.getPrice());
        assertEquals("10h", course.getDuration());
    }

    @Test
    void deactivate_setsCourseInactive() {
        Course course = new Course();
        course.setActive(true);

        course.deactivate();

        assertFalse(course.isActive());
    }

    @Test
    void lessonUpdate_updatesProvidedFields() {
        Lesson lesson = new Lesson();
        lesson.setTitle("Old lesson");
        lesson.setContent("Old content");
        lesson.setOrderIndex(1);

        lesson.updateLesson("New lesson", null, null, null, null, null, null, null);

        assertEquals("New lesson", lesson.getTitle());
        assertEquals("Old content", lesson.getContent());
        assertEquals(1, lesson.getOrderIndex());
    }

    @Test
    void lessonUpdate_keepsOrderIndexWhenNull() {
        Lesson lesson = new Lesson();
        lesson.setOrderIndex(3);

        lesson.updateLesson(null, "content", null, null, null, null, null, LocalDateTime.now());

        assertEquals(3, lesson.getOrderIndex());
        assertEquals("content", lesson.getContent());
        assertNull(lesson.getTitle());
    }
}
