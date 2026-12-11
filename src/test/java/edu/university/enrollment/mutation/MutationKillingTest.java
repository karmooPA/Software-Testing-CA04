package edu.university.enrollment.mutation;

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

/**
 * Targeted mutation-killing tests designed to eliminate every remaining
 * non-equivalent mutant (oracle / Revealability gaps, OO subclass mutations,
 * and state-counting / boundary conditions).
 */
public class MutationKillingTest {

    @Test
    void kill_auditPaymentRequiredAndWaitlistedOnRegister() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                ce.register(new Participant("p1", 25, 0, false, false), 42));
        assertEquals(RegistrationResult.WAITLISTED,
                ce.register(new Participant("p2", 25, 0, false, false), 43));

        // Kills VoidMethodCallMutator on CourseEnrollment:72 and :67 (Revealability)
        assertEquals(List.of(
                "PAYMENT_REQUIRED:p1:950:42",
                "WAITLISTED:p2"
        ), ce.getAuditLog());
    }

    @Test
    void kill_auditPaymentAcceptedFailedAndNoSpuriousUnlock() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("p1", 25, 0, false, false), 10);
        ce.register(new Participant("p2", 25, 0, false, false), 10);

        // Normal PENDING_PAYMENT pay must NOT log UNLOCKED (kills CourseEnrollment:109)
        // and MUST log PAYMENT_ACCEPTED (kills CourseEnrollment:117)
        assertEquals(PaymentResult.PAID, ce.pay("p1", true, 15));
        assertFalse(ce.getAuditLog().contains("UNLOCKED:p1"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_ACCEPTED:p1"));

        // Failed payments MUST log PAYMENT_FAILED with attempt number (kills CourseEnrollment:121)
        // and 3rd failure MUST log LOCKED with unlock epoch minute (kills CourseEnrollment:125)
        assertEquals(PaymentResult.FAILED, ce.pay("p2", false, 20));
        assertEquals(PaymentResult.FAILED, ce.pay("p2", false, 21));
        assertEquals(PaymentResult.LOCKED, ce.pay("p2", false, 22));
        assertFalse(ce.getAuditLog().contains("UNLOCKED:p2"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_FAILED:p2:1"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_FAILED:p2:2"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_FAILED:p2:3"));
        assertTrue(ce.getAuditLog().contains("LOCKED:p2:37"));
    }

    @Test
    void kill_auditCancelRefundedCancelledAndPromoted() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("p1", 25, 0, false, false), 1);
        ce.register(new Participant("w1", 25, 0, false, false), 2);
        ce.pay("p1", true, 3);

        // Cancel ENROLLED -> must log REFUNDED:p1 and PROMOTED:w1
        // Kills CourseEnrollment:138 (VoidMethodCall + EQUAL_ELSE) and :149 (VoidMethodCall)
        assertEquals(CancelResult.REFUNDED, ce.cancel("p1"));
        assertTrue(ce.getAuditLog().contains("REFUNDED:p1"));
        assertFalse(ce.getAuditLog().contains("CANCELLED:p1"));
        assertTrue(ce.getAuditLog().contains("PROMOTED:w1"));

        // Cancel PENDING_PAYMENT -> must log CANCELLED:w1 (NOT REFUNDED:w1)
        // Kills CourseEnrollment:138 (EQUAL_IF)
        assertEquals(CancelResult.CANCELLED, ce.cancel("w1"));
        assertTrue(ce.getAuditLog().contains("CANCELLED:w1"));
        assertFalse(ce.getAuditLog().contains("REFUNDED:w1"));
    }

    @Test
    void kill_ooMutation_scholarshipHasPrerequisiteWaiverFalse() {
        // Kills ScholarshipParticipant:17 BooleanTrueReturnValsMutator (OO Mutation)
        ScholarshipParticipant withoutWaiver =
                new ScholarshipParticipant("s1", 25, 1, false, false, 30, false);
        ScholarshipParticipant withWaiver =
                new ScholarshipParticipant("s2", 25, 1, false, false, 30, true);

        assertFalse(withoutWaiver.hasPrerequisiteWaiver());
        assertTrue(withWaiver.hasPrerequisiteWaiver());
    }

    @Test
    void kill_activeEnrollmentCountWithEnrolledLockedAndRejected() {
        // Kills CourseEnrollment:158 mutants in activeEnrollmentCount()
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);

        // Rejected record must NOT consume active capacity
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("rej", 10, 0, false, false), 1));

        // 1st seat: ENROLLED
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("e1", 25, 0, false, false), 2));
        assertEquals(PaymentResult.PAID, ce.pay("e1", true, 3));
        assertEquals(Status.ENROLLED, ce.getStatus("e1"));

        // 2nd seat: LOCKED (still counts toward active capacity)
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("l1", 25, 0, false, false), 4));
        ce.pay("l1", false, 5);
        ce.pay("l1", false, 6);
        assertEquals(PaymentResult.LOCKED, ce.pay("l1", false, 7));

        // Now active count == 2 (ENROLLED + LOCKED), so next valid participant must be WAITLISTED
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("w1", 25, 0, false, false), 8));
    }

    @Test
    void kill_validateParticipantValidScholarshipBoundaries() {
        // Kills CourseEnrollment:85 mutants in validateParticipant()
        CourseEnrollment ce = new CourseEnrollment(3, 1000, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                ce.register(new ScholarshipParticipant("s0", 25, 0, false, false, 0, false), 1));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                ce.register(new ScholarshipParticipant("s100", 25, 0, false, false, 100, false), 2));
        assertEquals(1000L - 50L, ce.getPayableAmount("s0"));
        assertEquals(0L, ce.getPayableAmount("s100"));
    }
}
