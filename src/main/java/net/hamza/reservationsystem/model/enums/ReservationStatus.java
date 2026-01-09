package net.hamza.reservationsystem.model.enums;

public enum ReservationStatus {
    PENDING, // Reservation created, awaiting confirmation
    CONFIRMED, // Reservation confirmed
    CANCELLED, // Reservation cancelled
    COMPLETED    // Reservation time has passed
}
