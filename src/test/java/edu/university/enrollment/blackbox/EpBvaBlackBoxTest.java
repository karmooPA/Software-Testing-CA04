package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Independent Black-Box tests covering Equivalence Partitioning (EP) and
 * exact Boundary Value Analysis (B-1, B, B+1) including dependent boundaries.
 */
public class EpBvaBlackBoxTest {

    // ---------- Constructor EP & BVA ----------

    @ParameterizedTest(name = "Invalid capacity={0} throws IllegalArgumentException")
    @ValueSource(ints = {-10, 0})
    void constructorRejectsNonPositiveCapacity(int capacity) {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(capacity, 100, false));
    }

    @ParameterizedTest(name = "Valid capacity={0} succeeds")
    @ValueSource(ints = {1, 2, 50})
    void constructorAcceptsPositiveCapacityBoundaries(int capacity) {
        CourseEnrollment ce = new CourseEnrollment(capacity, 100, false);
        assertEquals(capacity, ce.getCapacity());
    }

    @ParameterizedTest(name = "Invalid basePrice={0} throws IllegalArgumentException")
    @ValueSource(longs = {-100L, -1L})
    void constructorRejectsNegativeBasePrice(long basePrice) {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(1, basePrice, false));
    }

    @ParameterizedTest(name = "Valid basePrice={0} succeeds")
    @ValueSource(longs = {0L, 1L, 1000L})
    void constructorAcceptsNonNegativeBasePriceBoundaries(long basePrice) {
        CourseEnrollment ce = new CourseEnrollment(1, basePrice, false);
        Participant p = new Participant("p1", 20, 0, false, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 0));
    }

    // ---------- Participant ID EP & BVA ----------

    @ParameterizedTest(name = "Blank id \"{0}\" rejected with EMPTY_ID")
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void registerRejectsBlankIds(String rawId) {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant(rawId, 20, 0, false, false);
        assertEquals(RegistrationResult.REJECTED, ce.register(p, 1));
        assertTrue(ce.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    @Test
    void registerAcceptsSingleCharTrimmedId() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant(" a ", 20, 0, false, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 1));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("a"));
    }

    // ---------- Age Validation BVA (15, 16, 17, 99, 100, 101) ----------

    @ParameterizedTest(name = "age={0} -> expected={1}")
    @CsvSource({
            "15, REJECTED",
            "16, PAYMENT_REQUIRED",
            "17, PAYMENT_REQUIRED",
            "99, PAYMENT_REQUIRED",
            "100, PAYMENT_REQUIRED",
            "101, REJECTED"
    })
    void registerAgeBoundaries(int age, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("u-" + age, age, 0, false, false);
        assertEquals(expected, ce.register(p, 10));
    }

    // ---------- Completed Courses BVA (-1, 0, 1) ----------

    @ParameterizedTest(name = "completedCourses={0} -> expected={1}")
    @CsvSource({
            "-1, REJECTED",
            "0, PAYMENT_REQUIRED",
            "1, PAYMENT_REQUIRED"
    })
    void registerCompletedCoursesBoundaries(int completed, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("c-" + completed, 25, completed, false, false);
        assertEquals(expected, ce.register(p, 10));
    }

    // ---------- Blacklist Partition ----------

    @ParameterizedTest(name = "blacklisted={0} -> expected={1}")
    @CsvSource({
            "true, REJECTED",
            "false, PAYMENT_REQUIRED"
    })
    void registerBlacklistPartitions(boolean blacklisted, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("b-" + blacklisted, 25, 0, blacklisted, false);
        assertEquals(expected, ce.register(p, 10));
    }

    // ---------- Dependent Prerequisite Partition (advancedCourse x placementTest x subclass waiver) ----------

    @ParameterizedTest(name = "advanced={0}, placement={1}, scholarship={2}, waiver={3} -> {4}")
    @CsvSource({
            "false, false, false, false, PAYMENT_REQUIRED",
            "false, true,  false, false, PAYMENT_REQUIRED",
            "true,  false, false, false, REJECTED",
            "true,  true,  false, false, PAYMENT_REQUIRED",
            "true,  false, true,  false, REJECTED",
            "true,  false, true,  true,  PAYMENT_REQUIRED",
            "true,  true,  true,  false, PAYMENT_REQUIRED",
            "false, false, true,  false, PAYMENT_REQUIRED"
    })
    void registerPrerequisiteDependentPartitions(boolean advanced, boolean placement,
                                                 boolean isScholarship, boolean waiver,
                                                 RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, advanced);
        Participant p = isScholarship
                ? new ScholarshipParticipant("s1", 25, 0, false, placement, 20, waiver)
                : new Participant("p1", 25, 0, false, placement);
        assertEquals(expected, ce.register(p, 10));
    }

    // ---------- Scholarship Percent Validation BVA (-1, 0, 1, 99, 100, 101) ----------

    @ParameterizedTest(name = "scholarshipPercent={0} -> expected={1}")
    @CsvSource({
            "-1, REJECTED",
            "0, PAYMENT_REQUIRED",
            "1, PAYMENT_REQUIRED",
            "99, PAYMENT_REQUIRED",
            "100, PAYMENT_REQUIRED",
            "101, REJECTED"
    })
    void registerScholarshipPercentBoundaries(int pct, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        ScholarshipParticipant s = new ScholarshipParticipant("sp-" + pct, 25, 0, false, false, pct, false);
        assertEquals(expected, ce.register(s, 10));
    }

    // ---------- Dependent Discount Boundaries (completedCourses x scholarshipPercent x loyalty age 29/30/31) ----------

    @ParameterizedTest(name = "completed={0}, scholarshipPct={1} -> maxDiscount={2}")
    @CsvSource({
            "0, 4, 5",
            "0, 5, 5",
            "0, 6, 6",
            "1, 14, 15",
            "1, 15, 15",
            "1, 16, 16"
    })
    void scholarshipDependentDiscountBoundary(int completed, int scholarshipPct, int expectedMaxDiscount) {
        ScholarshipParticipant sp = new ScholarshipParticipant("s", 25, completed, false, false, scholarshipPct, false);
        assertEquals(expectedMaxDiscount, sp.getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "age={0}, isScholarship={1} (completed=1, placement=true, pct=20) -> payable={2}")
    @CsvSource({
            "29, false, 750",
            "30, false, 750",
            "31, false, 850",
            "29, true,  700",
            "30, true,  700",
            "31, true,  700"
    })
    void loyaltyAgeBoundariesRegularVsScholarship(int age, boolean isScholarship, long expectedPayable) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = isScholarship
                ? new ScholarshipParticipant("s", age, 1, false, true, 20, false)
                : new Participant("p", age, 1, false, true);
        assertEquals(expectedPayable, ce.calculatePayableAmount(p));
    }

    @ParameterizedTest(name = "scholarshipPct={0}, loyalty={1} -> payable={2}")
    @CsvSource({
            "89, true,  10",
            "90, true,  0",
            "91, true,  0",
            "99, false, 10",
            "100, false, 0",
            "105, false, 0"
    })
    void discountCapAt100Boundaries(int scholarshipPct, boolean loyaltyEligible, long expectedPayable) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        ScholarshipParticipant s = new ScholarshipParticipant(
                "s", 25, loyaltyEligible ? 1 : 0, false, loyaltyEligible, scholarshipPct, false);
        assertEquals(expectedPayable, ce.calculatePayableAmount(s));
    }

    // ---------- Capacity & Payment Lock Time Boundaries ----------

    @Test
    void capacitySaturationBoundaries() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        // active = 0 < 2 (capacity - 2)
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("p1", 20, 0, false, false), 1));
        // active = 1 < 2 (capacity - 1)
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("p2", 20, 0, false, false), 2));
        // active = 2 == capacity -> waitlisted
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("p3", 20, 0, false, false), 3));
    }

    @Test
    void paymentFailureAndLockExpiryBoundaries() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("p1", 20, 0, false, false), 10);

        // Attempt 1 (B-2), Attempt 2 (B-1), Attempt 3 (B)
        assertEquals(PaymentResult.FAILED, ce.pay("p1", false, 20));
        assertEquals(PaymentResult.FAILED, ce.pay("p1", false, 21));
        assertEquals(PaymentResult.LOCKED, ce.pay("p1", false, 22));
        long lockedUntil = ce.getLockedUntil("p1"); // 22 + 15 = 37
        assertEquals(37L, lockedUntil);

        // lockedUntil - 1 -> still LOCKED
        assertEquals(PaymentResult.LOCKED, ce.pay("p1", true, lockedUntil - 1));
        assertEquals(Status.LOCKED, ce.getStatus("p1"));

        // lockedUntil (B) -> unlocks and pays
        assertEquals(PaymentResult.PAID, ce.pay("p1", true, lockedUntil));
        assertEquals(Status.ENROLLED, ce.getStatus("p1"));

        // Also test lockedUntil + 1 (B+1) on second participant
        ce.register(new Participant("p2", 20, 0, false, false), 10);
        ce.pay("p2", false, 20);
        ce.pay("p2", false, 21);
        ce.pay("p2", false, 22);
        assertEquals(PaymentResult.PAID, ce.pay("p2", true, 38L));
        assertEquals(Status.ENROLLED, ce.getStatus("p2"));
    }
}
