package com.igcse.course.repository;

import com.igcse.course.entity.Course;
import com.igcse.course.entity.Enrollment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:course_repo_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CourseRepositoryTest {

    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private EnrollmentRepository enrollmentRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Course course(String title, long teacherId, boolean active) {
        Course course = new Course();
        course.setTitle(title);
        course.setTeacherId(teacherId);
        course.setCreatedBy(teacherId);
        course.setActive(active);
        return entityManager.persistAndFlush(course);
    }

    private void enroll(Course course, long userId) {
        Enrollment enrollment = new Enrollment();
        enrollment.setCourse(course);
        enrollment.setUserId(userId);
        entityManager.persistAndFlush(enrollment);
    }

    private List<Long> ids(List<Course> courses) {
        return courses.stream().map(Course::getCourseId).sorted().collect(Collectors.toList());
    }

    @Test
    void findCoursesByStudentId_returnsOnlyEnrolledCourses() {
        Course enrolled = course("Enrolled", 21L, true);
        Course other = course("Other", 21L, true);
        enroll(enrolled, 28L);
        entityManager.clear();

        assertEquals(List.of(enrolled.getCourseId()),
                ids(courseRepository.findCoursesByStudentId(28L)));
        assertTrue(courseRepository.findCoursesByStudentId(99L).isEmpty());
        assertEquals(2, courseRepository.findAll().size());
        assertTrue(!other.getCourseId().equals(enrolled.getCourseId()));
    }

    @Test
    void findRecommendedCourses_excludesEnrolledAndInactiveCourses() {
        Course recommended = course("Recommended", 21L, true);
        Course enrolled = course("Enrolled", 21L, true);
        course("Inactive", 21L, false);
        enroll(enrolled, 28L);
        entityManager.clear();

        assertEquals(List.of(recommended.getCourseId()),
                ids(courseRepository.findRecommendedCourses(28L)));
    }

    @Test
    void findByTeacherId_returnsCoursesOwnedOrCreatedByTeacher() {
        Course owned = course("Owned", 21L, true);
        Course createdByOnly = new Course();
        createdByOnly.setTitle("Created by only");
        createdByOnly.setTeacherId(99L);
        createdByOnly.setCreatedBy(21L);
        entityManager.persistAndFlush(createdByOnly);
        course("Not related", 25L, true);
        entityManager.clear();

        assertEquals(java.util.stream.Stream.of(owned.getCourseId(), createdByOnly.getCourseId())
                        .sorted().collect(Collectors.toList()),
                ids(courseRepository.findByTeacherId(21L)));
    }

    @Test
    void findByTitleContainingIgnoreCase_matchesPartialTitle() {
        Course java = course("Java cơ bản", 21L, true);
        course("Python cơ bản", 21L, true);
        entityManager.clear();

        assertEquals(List.of(java.getCourseId()),
                ids(courseRepository.findByTitleContainingIgnoreCase("JAVA")));
        assertEquals(2, courseRepository.findByTitleContainingIgnoreCase("cơ bản").size());
    }
}
