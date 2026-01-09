package net.hamza.reservationsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.hamza.reservationsystem.dto.reservation.AvailabilityResponse;
import net.hamza.reservationsystem.dto.reservation.CreateReservationRequest;
import net.hamza.reservationsystem.dto.reservation.ReservationResponse;
import net.hamza.reservationsystem.model.enums.ReservationStatus;
import net.hamza.reservationsystem.service.ReservationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST controller for reservation management.
 */
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
@Tag(name = "Reservations", description = "Reservation management endpoints")
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    @Operation(summary = "Create a new reservation")
    public ResponseEntity<ReservationResponse> createReservation(
            @Valid @RequestBody CreateReservationRequest request) {
        ReservationResponse response = reservationService.createReservation(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get reservations with optional filters")
    public ResponseEntity<List<ReservationResponse>> getReservations(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long resourceId,
            @RequestParam(required = false) ReservationStatus status) {
        List<ReservationResponse> reservations = reservationService.getReservations(userId, resourceId, status);
        return ResponseEntity.ok(reservations);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a reservation by ID")
    public ResponseEntity<ReservationResponse> getReservationById(@PathVariable Long id) {
        ReservationResponse response = reservationService.getReservationById(id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/confirm")
    @Operation(summary = "Confirm a pending reservation")
    public ResponseEntity<ReservationResponse> confirmReservation(@PathVariable Long id) {
        ReservationResponse response = reservationService.confirmReservation(id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel a reservation")
    public ResponseEntity<ReservationResponse> cancelReservation(@PathVariable Long id) {
        ReservationResponse response = reservationService.cancelReservation(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/resource/{resourceId}/availability")
    @Operation(summary = "Check resource availability for a time range")
    public ResponseEntity<AvailabilityResponse> checkAvailability(
            @PathVariable Long resourceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        AvailabilityResponse response = reservationService.checkAvailability(resourceId, start, end);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/resource/{resourceId}/calendar")
    @Operation(summary = "Get reservations for a resource within a time range (calendar view)")
    public ResponseEntity<List<ReservationResponse>> getCalendarView(
            @PathVariable Long resourceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        List<ReservationResponse> reservations = reservationService.getReservationsForCalendar(resourceId, from, to);
        return ResponseEntity.ok(reservations);
    }
}
