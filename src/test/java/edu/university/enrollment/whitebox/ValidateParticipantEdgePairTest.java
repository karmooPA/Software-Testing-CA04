package edu.university.enrollment.whitebox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent White-Box tests covering 100% of Feasible Edge-Pair requirements
 * on CourseEnrollment.validateParticipant (// TARGET: CFG, lines 77-89).
 *
 * CFG Node Mapping:
 *   N1  (L79): p.getId().isBlank()                 -> T: R1 ("EMPTY_ID"), F: N2a
 *   N2a (L80): p.getAge() < 16                     -> T: R2 ("AGE_OUT_OF_RANGE"), F: N2b
 *   N2b (L80): p.getAge() > 100                    -> T: R2 ("AGE_OUT_OF_RANGE"), F: N3
 *   N3  (L81): p.isBlacklisted()                   -> T: R3 ("BLACKLISTED"), F: N4
 *   N4  (L82): p.getCompletedCourses() < 0         -> T: R4 ("INVALID_HISTORY"), F: N5
 *   N5  (L83): !p.satisfiesCoursePrerequisite(...) -> T: R5 ("PREREQUISITE"), F: N6
 *   N6  (L84): p instanceof ScholarshipParticipant -> T: N7a, F: R7 (null)
 *   N7a (L85): scholarshipPercent < 0              -> T: R6 ("INVALID_SCHOLARSHIP"), F: N7b
 *   N7b (L85): scholarshipPercent > 100            -> T: R6 ("INVALID_SCHOLARSHIP"), F: R7 (null)
 */
public class ValidateParticipantEdgePairTest {

    @Test
    void tp1_path_N1_R1_emptyId() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("  ", 25, 1, false, true), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    @Test
    void tp2a_path_N1_N2a_R2_ageBelowMin() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("u1", 15, 1, false, true), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:u1:AGE_OUT_OF_RANGE"));
    }

    @Test
    void tp2b_path_N1_N2a_N2b_R2_ageAboveMax() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("u2", 101, 1, false, true), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:u2:AGE_OUT_OF_RANGE"));
    }

    @Test
    void tp3_path_N1_N2a_N2b_N3_R3_blacklisted() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("u3", 25, 1, true, true), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:u3:BLACKLISTED"));
    }

    @Test
    void tp4_path_N1_N2a_N2b_N3_N4_R4_negativeCompletedCourses() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("u4", 25, -1, false, true), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:u4:INVALID_HISTORY"));
    }

    @Test
    void tp5_path_N1_N2a_N2b_N3_N4_N5_R5_prerequisiteFailed() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("u5", 25, 1, false, false), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:u5:PREREQUISITE"));
    }

    @Test
    void tp6_path_N1_N2a_N2b_N3_N4_N5_N6_R7_validRegularParticipant() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("u6", 25, 1, false, true), 1));
    }

    @Test
    void tp7a_path_N1_to_N6_N7a_R6_scholarshipPercentNegative() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED,
                ce.register(new ScholarshipParticipant("s1", 25, 1, false, true, -1, false), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:s1:INVALID_SCHOLARSHIP"));
    }

    @Test
    void tp7b_path_N1_to_N6_N7a_N7b_R6_scholarshipPercentOver100() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        assertEquals(RegistrationResult.REJECTED,
                ce.register(new ScholarshipParticipant("s2", 25, 1, false, true, 101, false), 1));
        assertTrue(ce.getAuditLog().contains("REJECTED:s2:INVALID_SCHOLARSHIP"));
    }

    @Test
    void tp8_path_N1_to_N6_N7a_N7b_R7_validScholarshipParticipant_missedByBaseline() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        // Covers Edge-Pair [N6, N7a, N7b] and [N7a, N7b, R7] which baseline_ai missed completely
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                ce.register(new ScholarshipParticipant("s3", 25, 1, false, true, 50, false), 1));
    }
}
