package net.hamza.reservationsystem.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hamza.reservationsystem.config.ReservationProperties;
import net.hamza.reservationsystem.dto.reservation.AvailabilityResponse;
import net.hamza.reservationsystem.dto.reservation.CreateReservationRequest;
import net.hamza.reservationsystem.dto.reservation.ReservationResponse;
import net.hamza.reservationsystem.exception.ReservationConflictException;
import net.hamza.reservationsystem.exception.ResourceNotFoundException;
import net.hamza.reservationsystem.model.*;
import net.hamza.reservationsystem.model.enums.ReservationStatus;
import net.hamza.reservationsystem.exception.*;
import net.hamza.reservationsystem.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service for managing reservations.
 * Implements concurrency-safe reservation creation using pessimistic locking.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final UserService userService;
    private final ResourceService resourceService;
    private final ReservationProperties properties;

    /**
     * Create a new reservation with concurrency-safe conflict detection.
     * Uses pessimistic locking to prevent race conditions.
     */
    public ReservationResponse createReservation(CreateReservationRequest request) {
        log.info("Creating reservation for user {} on resource {} from {} to {}",
                request.getUserId(), request.getResourceId(),
                request.getStartTime(), request.getEndTime());

        // Step 1: Validate all business rules
        validateReservationRequest(request);

        // Step 2: Fetch entities (validates they exist)
        User user = userService.findUserById(request.getUserId());
        Resource resource = resourceService.findResourceById(request.getResourceId());

        // Check if resource is active
        if (!resource.getActive()) {
            throw new BusinessRuleViolationException("Cannot reserve an inactive resource");
        }

        // Step 3: Check user's active reservation limit
        long activeCount = reservationRepository.countActiveReservationsByUser(
                request.getUserId(), LocalDateTime.now());
        if (activeCount >= properties.getMaxActivePerUser()) {
            throw new BusinessRuleViolationException(
                    String.format("User has reached the maximum limit of %d active reservations",
                            properties.getMaxActivePerUser()));
        }

        // Step 4: Check for conflicts WITH PESSIMISTIC LOCK
        // This is the critical section - the lock prevents other transactions
        // from reading or modifying overlapping reservations until we're done
        List<Reservation> conflicts = reservationRepository.findOverlappingReservationsWithLock(
                request.getResourceId(),
                request.getStartTime(),
                request.getEndTime());

        if (!conflicts.isEmpty()) {
            log.warn("Reservation conflict detected for resource {} at {} - {}",
                    request.getResourceId(), request.getStartTime(), request.getEndTime());
            throw new ReservationConflictException(request.getResourceId());
        }

        // Step 5: Create and save the reservation
        Reservation reservation = Reservation.builder()
                .user(user)
                .resource(resource)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .notes(request.getNotes())
                .status(ReservationStatus.PENDING)
                .build();

        Reservation savedReservation = reservationRepository.save(reservation);
        log.info("Created reservation with ID: {}", savedReservation.getId());

        return ReservationResponse.fromEntity(savedReservation);
    }

    /**
     * Confirm a pending reservation.
     */
    public ReservationResponse confirmReservation(Long id) {
        log.info("Confirming reservation with ID: {}", id);

        Reservation reservation = findReservationById(id);

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new BusinessRuleViolationException(
                    "Only PENDING reservations can be confirmed. Current status: " + reservation.getStatus());
        }

        reservation.setStatus(ReservationStatus.CONFIRMED);
        Reservation savedReservation = reservationRepository.save(reservation);

        log.info("Confirmed reservation with ID: {}", id);
        return ReservationResponse.fromEntity(savedReservation);
    }

    /**
     * Cancel a reservation if within the allowed cancellation window.
     */
    public ReservationResponse cancelReservation(Long id) {
        log.info("Cancelling reservation with ID: {}", id);

        Reservation reservation = findReservationById(id);

        // Check if already cancelled or completed
        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new BusinessRuleViolationException("Reservation is already cancelled");
        }
        if (reservation.getStatus() == ReservationStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Cannot cancel a completed reservation");
        }

        // Check cancellation buffer
        if (!reservation.canBeCancelled(properties.getCancellationBufferHours())) {
            throw new BusinessRuleViolationException(
                    String.format("Reservations must be cancelled at least %d hour(s) before start time",
                            properties.getCancellationBufferHours()));
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation savedReservation = reservationRepository.save(reservation);

        log.info("Cancelled reservation with ID: {}", id);
        return ReservationResponse.fromEntity(savedReservation);
    }

    /**
     * Get a reservation by ID.
     */
    @Transactional(readOnly = true)
    public ReservationResponse getReservationById(Long id) {
        log.debug("Fetching reservation with ID: {}", id);
        Reservation reservation = findReservationById(id);
        return ReservationResponse.fromEntity(reservation);
    }

    /**
     * Get all reservations with optional filters.
     */
    @Transactional(readOnly = true)
    public List<ReservationResponse> getReservations(Long userId, Long resourceId, ReservationStatus status) {
        log.debug("Fetching reservations with filters - userId: {}, resourceId: {}, status: {}",
                userId, resourceId, status);

        List<Reservation> reservations;

        if (userId != null && status != null) {
            reservations = reservationRepository.findByUserIdAndStatus(userId, status);
        } else if (resourceId != null && status != null) {
            reservations = reservationRepository.findByResourceIdAndStatus(resourceId, status);
        } else if (userId != null) {
            reservations = reservationRepository.findByUserId(userId);
        } else if (resourceId != null) {
            reservations = reservationRepository.findByResourceId(resourceId);
        } else if (status != null) {
            reservations = reservationRepository.findByStatus(status);
        } else {
            reservations = reservationRepository.findAll();
        }

        return reservations.stream()
                .map(ReservationResponse::fromEntity)
                .toList();
    }

    /**
     * Check availability for a resource within a time range.
     */
    @Transactional(readOnly = true)
    public AvailabilityResponse checkAvailability(Long resourceId, LocalDateTime start, LocalDateTime end) {
        log.debug("Checking availability for resource {} from {} to {}", resourceId, start, end);

        Resource resource = resourceService.findResourceById(resourceId);

        List<Reservation> conflicts = reservationRepository.findOverlappingReservations(
                resourceId, start, end);

        List<AvailabilityResponse.TimeSlot> conflictingSlots = conflicts.stream()
                .map(r -> AvailabilityResponse.TimeSlot.builder()
                        .reservationId(r.getId())
                        .startTime(r.getStartTime())
                        .endTime(r.getEndTime())
                        .build())
                .toList();

        return AvailabilityResponse.builder()
                .resourceId(resourceId)
                .resourceName(resource.getName())
                .queryStart(start)
                .queryEnd(end)
                .available(conflicts.isEmpty())
                .conflictingSlots(conflictingSlots)
                .build();
    }

    /**
     * Get reservations for a resource within a time range (calendar view).
     */
    @Transactional(readOnly = true)
    public List<ReservationResponse> getReservationsForCalendar(Long resourceId,
                                                                LocalDateTime from,
                                                                LocalDateTime to) {
        log.debug("Fetching reservations for calendar - resource: {}, from: {}, to: {}",
                resourceId, from, to);

        return reservationRepository.findByResourceIdAndTimeRange(resourceId, from, to).stream()
                .map(ReservationResponse::fromEntity)
                .toList();
    }

    /**
     * Validate reservation request against business rules.
     */
    private void validateReservationRequest(CreateReservationRequest request) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startTime = request.getStartTime();
        LocalDateTime endTime = request.getEndTime();

        // Rule 1: End time must be after start time
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleViolationException("End time must be after start time");
        }

        // Rule 2: Start time must be in the future
        if (startTime.isBefore(now)) {
            throw new BusinessRuleViolationException("Reservation start time must be in the future");
        }

        // Rule 3: Cannot book more than X days in advance
        LocalDateTime maxAdvanceDate = now.plusDays(properties.getMaxAdvanceDays());
        if (startTime.isAfter(maxAdvanceDate)) {
            throw new BusinessRuleViolationException(
                    String.format("Reservations cannot be made more than %d days in advance",
                            properties.getMaxAdvanceDays()));
        }

        // Rule 4: Minimum duration
        Duration duration = Duration.between(startTime, endTime);
        long durationMinutes = duration.toMinutes();
        if (durationMinutes < properties.getMinDurationMinutes()) {
            throw new BusinessRuleViolationException(
                    String.format("Reservation duration must be at least %d minutes",
                            properties.getMinDurationMinutes()));
        }

        // Rule 5: Maximum duration
        long durationHours = duration.toHours();
        if (durationHours > properties.getMaxDurationHours()) {
            throw new BusinessRuleViolationException(
                    String.format("Reservation duration cannot exceed %d hours",
                            properties.getMaxDurationHours()));
        }
    }

    /**
     * Find reservation by ID.
     */
    private Reservation findReservationById(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", id));
    }
}

