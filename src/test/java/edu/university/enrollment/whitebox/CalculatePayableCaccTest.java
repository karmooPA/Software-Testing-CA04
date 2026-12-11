package edu.university.enrollment.whitebox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Independent White-Box tests satisfying Correlated Active Clause Coverage (CACC)
 * on CourseEnrollment.calculatePayableAmount (// TARGET: CACC, lines 95-97).
 *
 * Predicate: P = a && b && (c || d)
 *   a: participant.getCompletedCourses() > 0
 *   b: participant.hasPassedPlacementTest()
 *   c: participant.getAge() <= 30
 *   d: participant instanceof ScholarshipParticipant
 *
 * CACC Pairs:
 *   Major Clause a: (T1: T,T,T,F -> P=T) vs (T2: F,T,T,F -> P=F)
 *   Major Clause b: (T1: T,T,T,F -> P=T) vs (T3: T,F,T,F -> P=F)
 *   Major Clause c: (T1: T,T,T,F -> P=T) vs (T4: T,T,F,F -> P=F)
 *   Major Clause d: (T5: T,T,F,T -> P=T) vs (T4: T,T,F,F -> P=F)
 */
public class CalculatePayableCaccTest {

    private final CourseEnrollment course = new CourseEnrollment(5, 1000, false);

    @Test
    void cacc_majorClauseA_completedCoursesPositiveDeterminesPredicate() {
        // T1: a=T, b=T, c=T, d=F => P=T (15% + 10% = 25% -> 750)
        Participant t1 = new Participant("t1", 25, 1, false, true);
        // T2: a=F, b=T, c=T, d=F => P=F (5% + 0% = 5% -> 950)
        Participant t2 = new Participant("t2", 25, 0, false, true);

        assertEquals(750L, course.calculatePayableAmount(t1));
        assertEquals(950L, course.calculatePayableAmount(t2));
    }

    @Test
    void cacc_majorClauseB_placementTestPassedDeterminesPredicate() {
        // T1: a=T, b=T, c=T, d=F => P=T (15% + 10% = 25% -> 750)
        Participant t1 = new Participant("t1", 25, 1, false, true);
        // T3: a=T, b=F, c=T, d=F => P=F (15% + 0% = 15% -> 850)
        Participant t3 = new Participant("t3", 25, 1, false, false);

        assertEquals(750L, course.calculatePayableAmount(t1));
        assertEquals(850L, course.calculatePayableAmount(t3));
    }

    @Test
    void cacc_majorClauseC_ageAtMost30DeterminesPredicate() {
        // T1: a=T, b=T, c=T, d=F => P=T (15% + 10% = 25% -> 750)
        Participant t1 = new Participant("t1", 25, 1, false, true);
        // T4: a=T, b=T, c=F, d=F => P=F (15% + 0% = 15% -> 850)
        Participant t4 = new Participant("t4", 35, 1, false, true);

        assertEquals(750L, course.calculatePayableAmount(t1));
        assertEquals(850L, course.calculatePayableAmount(t4));
    }

    @Test
    void cacc_majorClauseD_scholarshipSubclassDeterminesPredicate() {
        // T5: a=T, b=T, c=F, d=T => P=T (max(15%, 20%) + 10% = 30% -> 700)
        Participant t5 = new ScholarshipParticipant("t5", 35, 1, false, true, 20, false);
        // T4: a=T, b=T, c=F, d=F => P=F (15% + 0% = 15% -> 850)
        Participant t4 = new Participant("t4", 35, 1, false, true);

        assertEquals(700L, course.calculatePayableAmount(t5));
        assertEquals(850L, course.calculatePayableAmount(t4));
    }
}
