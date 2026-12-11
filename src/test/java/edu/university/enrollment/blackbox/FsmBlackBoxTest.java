package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent Black-Box tests covering 100% of FSM transitions (legal and illegal)
 * plus 4 critical Transition-Pair scenarios.
 */
public class FsmBlackBoxTest {

    // ---------- Legal Single Transitions ----------

    @Test
    void legalRegistrationTransitionsFromNew() {
        CourseEnrollment ce = new CourseEnrollment(1, 500, false);

        // NEW -> REJECTED
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("r1", 10, 0, false, false), 1));
        assertEquals(Status.REJECTED, ce.getStatus("r1"));

        // NEW -> PENDING_PAYMENT
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("p1", 20, 0, false, false), 2));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("p1"));

        // NEW -> WAITLISTED (capacity full)
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("w1", 20, 0, false, false), 3));
        assertEquals(Status.WAITLISTED, ce.getStatus("w1"));
    }

    @Test
    void legalCancelFromWaitlistedAndEnrolledWithEmptyWaitlist() {
        CourseEnrollment ce = new CourseEnrollment(1, 500, false);
        ce.register(new Participant("p1", 20, 0, false, false), 1);
        ce.register(new Participant("w1", 20, 0, false, false), 2);

        // WAITLISTED -> CANCELLED
        assertEquals(CancelResult.CANCELLED, ce.cancel("w1"));
        assertEquals(Status.CANCELLED, ce.getStatus("w1"));
        assertTrue(ce.getWaitlistSnapshot().isEmpty());

        // PENDING_PAYMENT -> ENROLLED -> CANCELLED (with empty waitlist)
        assertEquals(PaymentResult.PAID, ce.pay("p1", true, 3));
        assertEquals(CancelResult.REFUNDED, ce.cancel("p1"));
        assertEquals(Status.CANCELLED, ce.getStatus("p1"));
    }

    // ---------- Illegal Transitions Across All States ----------

    @Test
    void illegalTransitionsFromAllStates() {
        CourseEnrollment ce = new CourseEnrollment(2, 500, false);

        // From NEW (unregistered)
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("ghost", true, 1));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("ghost"));

        // From REJECTED
        Participant rejected = new Participant("rej", 12, 0, false, false);
        ce.register(rejected, 1);
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(rejected, 2));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("rej", true, 2));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("rej"));

        // From PENDING_PAYMENT -> duplicate register
        Participant p1 = new Participant("p1", 20, 0, false, false);
        ce.register(p1, 1);
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(p1, 2));

        // From ENROLLED -> duplicate register, pay
        ce.pay("p1", true, 3);
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(p1, 4));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("p1", true, 4));

        // From LOCKED -> duplicate register, cancel
        Participant p2 = new Participant("p2", 20, 0, false, false);
        ce.register(p2, 1);
        ce.pay("p2", false, 2);
        ce.pay("p2", false, 3);
        ce.pay("p2", false, 4);
        assertEquals(Status.LOCKED, ce.getStatus("p2"));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(p2, 5));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("p2"));

        // From WAITLISTED -> duplicate register, pay
        Participant w1 = new Participant("w1", 20, 0, false, false);
        assertEquals(RegistrationResult.WAITLISTED, ce.register(w1, 6));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(w1, 7));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("w1", true, 7));

        // From CANCELLED -> duplicate register, pay, cancel
        ce.cancel("w1");
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(w1, 8));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("w1", true, 8));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("w1"));
    }

    // ---------- Critical Transition-Pairs (TP1 - TP4) ----------

    @Test
    void transitionPair1_lockThenUnlockWithFailedPaymentRelocksImmediately() {
        CourseEnrollment ce = new CourseEnrollment(1, 500, false);
        ce.register(new Participant("p1", 22, 0, false, false), 0);

        ce.pay("p1", false, 1);
        ce.pay("p1", false, 2);
        // Transition 1: PENDING_PAYMENT(f=2) --pay(false)--> LOCKED (until 18)
        assertEquals(PaymentResult.LOCKED, ce.pay("p1", false, 3));
        assertEquals(18L, ce.getLockedUntil("p1"));

        // Transition 2: LOCKED --pay(false, t=18)--> UNLOCKED then immediately LOCKED (until 33)
        assertEquals(PaymentResult.LOCKED, ce.pay("p1", false, 18));
        assertEquals(Status.LOCKED, ce.getStatus("p1"));
        assertEquals(4, ce.getFailedAttempts("p1"));
        assertEquals(33L, ce.getLockedUntil("p1"));
        assertTrue(ce.getAuditLog().contains("UNLOCKED:p1"));
        assertTrue(ce.getAuditLog().contains("LOCKED:p1:33"));
    }

    @Test
    void transitionPair2_enrollThenRefundPromotesWaitlistedWhoThenEnrolls() {
        CourseEnrollment ce = new CourseEnrollment(1, 500, false);
        ce.register(new Participant("p1", 22, 0, false, false), 1);
        ce.register(new Participant("w1", 23, 0, false, false), 2);
        ce.register(new Participant("w2", 24, 0, false, false), 3);

        // Transition 1: PENDING_PAYMENT --pay(true)--> ENROLLED
        assertEquals(PaymentResult.PAID, ce.pay("p1", true, 4));
        // Transition 2: ENROLLED --cancel--> CANCELLED (REFUNDED) & w1 promoted to PENDING_PAYMENT
        assertEquals(CancelResult.REFUNDED, ce.cancel("p1"));
        assertEquals(Status.CANCELLED, ce.getStatus("p1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("w1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("w2"));
        assertEquals(List.of("w2"), ce.getWaitlistSnapshot());

        // Promoted w1 completes payment -> ENROLLED
        assertEquals(PaymentResult.PAID, ce.pay("w1", true, 5));
        assertEquals(Status.ENROLLED, ce.getStatus("w1"));
    }

    @Test
    void transitionPair3_cancelPendingDoesNotPromoteWaitlistAndBlocksReregister() {
        CourseEnrollment ce = new CourseEnrollment(1, 500, false);
        Participant p1 = new Participant("p1", 22, 0, false, false);
        ce.register(p1, 1);
        ce.register(new Participant("w1", 23, 0, false, false), 2);

        // Transition 1: PENDING_PAYMENT --cancel--> CANCELLED (must NOT promote w1!)
        assertEquals(CancelResult.CANCELLED, ce.cancel("p1"));
        assertEquals(Status.CANCELLED, ce.getStatus("p1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("w1"));
        assertEquals(List.of("w1"), ce.getWaitlistSnapshot());

        // Transition 2: CANCELLED --register--> ALREADY_PROCESSED
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(p1, 3));
    }

    @Test
    void transitionPair4_failTwiceThenSucceedResetsFailedAttempts() {
        CourseEnrollment ce = new CourseEnrollment(1, 500, false);
        ce.register(new Participant("p1", 22, 0, false, false), 1);

        // Transition 1: PENDING_PAYMENT(f=0) -> f=1 -> f=2
        assertEquals(PaymentResult.FAILED, ce.pay("p1", false, 2));
        assertEquals(PaymentResult.FAILED, ce.pay("p1", false, 3));
        assertEquals(2, ce.getFailedAttempts("p1"));

        // Transition 2: PENDING_PAYMENT(f=2) --pay(true)--> ENROLLED (failedAttempts reset to 0)
        assertEquals(PaymentResult.PAID, ce.pay("p1", true, 4));
        assertEquals(Status.ENROLLED, ce.getStatus("p1"));
        assertEquals(0, ce.getFailedAttempts("p1"));
    }
}
