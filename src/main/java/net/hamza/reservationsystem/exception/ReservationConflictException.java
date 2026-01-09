package net.hamza.reservationsystem.exception;


/**
 * Exception thrown when a reservation conflicts with an existing one.
 * This occurs when trying to book a resource for a time slot that overlaps
 * with an existing PENDING or CONFIRMED reservation.
 */
public class ReservationConflictException extends BusinessExeception {

    public ReservationConflictException(String message) {
        super(message);
    }

    public ReservationConflictException(Long resourceId) {
        super(String.format("Resource %d is already reserved for the requested time slot", resourceId));
    }
}
