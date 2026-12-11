package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class BaselineCourseEnrollmentTest {

    @Test
    void constructorRejectsInvalidCapacityAndBasePrice() {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(0, 1000, false));
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(-3, 1000, false));
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(1, -1, false));

        CourseEnrollment valid = new CourseEnrollment(1, 0, true);
        assertEquals(1, valid.getCapacity());
    }

    @Test
    void participantAndScholarshipParticipantGettersAndRules() {
        assertThrows(NullPointerException.class, () -> new Participant(null, 20, 0, false, false));

        Participant novice = new Participant(" p1 ", 20, 0, false, false);
        assertEquals("p1", novice.getId());
        assertEquals(20, novice.getAge());
        assertEquals(0, novice.getCompletedCourses());
        assertFalse(novice.isBlacklisted());
        assertFalse(novice.hasPassedPlacementTest());
        assertEquals(5, novice.getMaximumDiscountPercent());
        assertTrue(novice.satisfiesCoursePrerequisite(false));
        assertFalse(novice.satisfiesCoursePrerequisite(true));

        Participant experienced = new Participant("p2", 25, 2, false, true);
        assertEquals(15, experienced.getMaximumDiscountPercent());
        assertTrue(experienced.satisfiesCoursePrerequisite(true));

        ScholarshipParticipant scholar = new ScholarshipParticipant("s1", 35, 1, false, false, 40, true);
        assertEquals(40, scholar.getScholarshipPercent());
        assertTrue(scholar.hasPrerequisiteWaiver());
        assertEquals(40, scholar.getMaximumDiscountPercent());
        assertTrue(scholar.satisfiesCoursePrerequisite(true));

        ScholarshipParticipant lowScholar = new ScholarshipParticipant("s2", 22, 1, false, false, 10, false);
        assertEquals(15, lowScholar.getMaximumDiscountPercent());
        assertFalse(lowScholar.satisfiesCoursePrerequisite(true));
    }

    @Test
    void registerRejectsInvalidParticipantsWithExpectedAuditReasons() {
        CourseEnrollment advanced = new CourseEnrollment(5, 1000, true);

        assertThrows(NullPointerException.class, () -> advanced.register(null, 10));

        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new Participant("   ", 20, 1, false, true), 10));
        assertEquals(Status.REJECTED, advanced.getStatus(""));
        assertEquals(0L, advanced.getPayableAmount(""));

        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new Participant("tooYoung", 15, 1, false, true), 10));
        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new Participant("tooOld", 101, 1, false, true), 10));
        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new Participant("blk", 20, 1, true, true), 10));
        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new Participant("negHist", 20, -1, false, true), 10));
        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new Participant("noPrereq", 20, 1, false, false), 10));
        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new ScholarshipParticipant("schNeg", 20, 1, false, true, -1, false), 10));
        assertEquals(RegistrationResult.REJECTED,
                advanced.register(new ScholarshipParticipant("schOver", 20, 1, false, true, 101, false), 10));

        List<String> log = advanced.getAuditLog();
        assertTrue(log.contains("REJECTED::EMPTY_ID"));
        assertTrue(log.contains("REJECTED:tooYoung:AGE_OUT_OF_RANGE"));
        assertTrue(log.contains("REJECTED:tooOld:AGE_OUT_OF_RANGE"));
        assertTrue(log.contains("REJECTED:blk:BLACKLISTED"));
        assertTrue(log.contains("REJECTED:negHist:INVALID_HISTORY"));
        assertTrue(log.contains("REJECTED:noPrereq:PREREQUISITE"));
        assertTrue(log.contains("REJECTED:schNeg:INVALID_SCHOLARSHIP"));
        assertTrue(log.contains("REJECTED:schOver:INVALID_SCHOLARSHIP"));
    }

    @Test
    void registerAcceptsAgeBoundariesAndRejectsDuplicateId() {
        CourseEnrollment course = new CourseEnrollment(3, 1000, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("minAge", 16, 0, false, false), 1));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("maxAge", 100, 0, false, false), 2));
        assertEquals(RegistrationResult.ALREADY_PROCESSED,
                course.register(new Participant("minAge", 16, 0, false, false), 3));

        assertEquals(Status.PENDING_PAYMENT, course.getStatus("minAge"));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("maxAge"));
    }

    @Test
    void calculatePayableAmountAppliesRegularLoyaltyAndScholarshipRules() {
        CourseEnrollment course = new CourseEnrollment(5, 1000, false);

        assertThrows(NullPointerException.class, () -> course.calculatePayableAmount(null));

        // 0 completed courses -> 5% base discount
        assertEquals(950L, course.calculatePayableAmount(new Participant("p1", 25, 0, false, true)));
        // >0 completed, placement passed, age <= 30 -> 15% + 10% loyalty = 25%
        assertEquals(750L, course.calculatePayableAmount(new Participant("p2", 30, 1, false, true)));
        // >0 completed, placement passed, age > 30 (regular) -> no loyalty -> 15%
        assertEquals(850L, course.calculatePayableAmount(new Participant("p3", 31, 1, false, true)));
        // >0 completed, placement not passed -> no loyalty -> 15%
        assertEquals(850L, course.calculatePayableAmount(new Participant("p4", 25, 1, false, false)));
        // Scholarship > 30 with completed > 0 and placement passed -> gets loyalty: max(15, 40) + 10 = 50%
        assertEquals(500L, course.calculatePayableAmount(
                new ScholarshipParticipant("s1", 35, 2, false, true, 40, false)));
        // Scholarship 0 completed courses -> no loyalty -> 60%
        assertEquals(400L, course.calculatePayableAmount(
                new ScholarshipParticipant("s2", 25, 0, false, false, 60, true)));
        // Discount capped at 100%
        assertEquals(0L, course.calculatePayableAmount(
                new ScholarshipParticipant("s3", 25, 3, false, true, 95, false)));
    }

    @Test
    void paymentSuccessAndNotPayableStates() {
        CourseEnrollment course = new CourseEnrollment(2, 1000, false);

        assertEquals(PaymentResult.NOT_PAYABLE, course.pay("unknown", true, 10));

        course.register(new Participant("p1", 22, 1, false, true), 10);
        assertEquals(750L, course.getPayableAmount("p1"));
        assertEquals(PaymentResult.PAID, course.pay("p1", true, 15));
        assertEquals(Status.ENROLLED, course.getStatus("p1"));
        assertEquals(0, course.getFailedAttempts("p1"));

        // Already enrolled cannot pay again
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay("p1", true, 20));
    }

    @Test
    void paymentFailureLocksAfterThreeAttemptsAndUnlocksAfterFifteenMinutes() {
        CourseEnrollment course = new CourseEnrollment(2, 1000, false);
        course.register(new Participant("p1", 22, 0, false, false), 100);

        assertEquals(PaymentResult.FAILED, course.pay("p1", false, 101));
        assertEquals(1, course.getFailedAttempts("p1"));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("p1"));

        assertEquals(PaymentResult.FAILED, course.pay("p1", false, 102));
        assertEquals(2, course.getFailedAttempts("p1"));

        assertEquals(PaymentResult.LOCKED, course.pay("p1", false, 103));
        assertEquals(3, course.getFailedAttempts("p1"));
        assertEquals(Status.LOCKED, course.getStatus("p1"));
        assertEquals(118L, course.getLockedUntil("p1"));

        // Still locked before epoch minute 118
        assertEquals(PaymentResult.LOCKED, course.pay("p1", true, 117));
        assertEquals(Status.LOCKED, course.getStatus("p1"));

        // Unlocks at epoch minute 118 and succeeds
        assertEquals(PaymentResult.PAID, course.pay("p1", true, 118));
        assertEquals(Status.ENROLLED, course.getStatus("p1"));
        assertEquals(0, course.getFailedAttempts("p1"));
        assertTrue(course.getAuditLog().contains("UNLOCKED:p1"));
    }

    @Test
    void failedPaymentRightAfterUnlockRelocksImmediately() {
        CourseEnrollment course = new CourseEnrollment(2, 1000, false);
        course.register(new Participant("p1", 22, 0, false, false), 10);
        course.pay("p1", false, 11);
        course.pay("p1", false, 12);
        assertEquals(PaymentResult.LOCKED, course.pay("p1", false, 13));
        assertEquals(28L, course.getLockedUntil("p1"));

        assertEquals(PaymentResult.LOCKED, course.pay("p1", false, 28));
        assertEquals(4, course.getFailedAttempts("p1"));
        assertEquals(Status.LOCKED, course.getStatus("p1"));
        assertEquals(43L, course.getLockedUntil("p1"));
    }

    @Test
    void waitlistAndCancellationPromotionWorkflow() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);

        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("missing"));

        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("p1", 22, 0, false, false), 1));
        assertEquals(RegistrationResult.WAITLISTED,
                course.register(new Participant("p2", 23, 0, false, false), 2));
        assertEquals(RegistrationResult.WAITLISTED,
                course.register(new Participant("p3", 24, 0, false, false), 3));

        assertEquals(Status.WAITLISTED, course.getStatus("p2"));
        assertEquals(List.of("p2", "p3"), course.getWaitlistSnapshot());
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay("p2", true, 4));

        // Cancel waitlisted participant p2
        assertEquals(CancelResult.CANCELLED, course.cancel("p2"));
        assertEquals(Status.CANCELLED, course.getStatus("p2"));
        assertEquals(List.of("p3"), course.getWaitlistSnapshot());

        // Enroll p1 then cancel p1 -> refunds and promotes p3
        assertEquals(PaymentResult.PAID, course.pay("p1", true, 5));
        assertEquals(CancelResult.REFUNDED, course.cancel("p1"));
        assertEquals(Status.CANCELLED, course.getStatus("p1"));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("p3"));
        assertTrue(course.getWaitlistSnapshot().isEmpty());

        // Cancelling already cancelled or pending payment
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("p1"));
        assertEquals(CancelResult.CANCELLED, course.cancel("p3"));
        assertEquals(Status.CANCELLED, course.getStatus("p3"));
    }

    @Test
    void lockedAndRejectedParticipantsCannotBeCancelledAndUnknownPayableThrows() {
        CourseEnrollment course = new CourseEnrollment(2, 500, true);
        course.register(new Participant("bad", 14, 0, false, false), 1);
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("bad"));

        course.register(new Participant("good", 20, 0, false, true), 1);
        course.pay("good", false, 2);
        course.pay("good", false, 3);
        course.pay("good", false, 4);
        assertEquals(Status.LOCKED, course.getStatus("good"));
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("good"));

        assertNull(course.getStatus("unknown"));
        assertEquals(0, course.getFailedAttempts("unknown"));
        assertEquals(0L, course.getLockedUntil("unknown"));
        assertThrows(IllegalArgumentException.class, () -> course.getPayableAmount("unknown"));
    }
}
