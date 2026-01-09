package net.hamza.reservationsystem.repository;

import jakarta.persistence.LockModeType;
import net.hamza.reservationsystem.model.Reservation;
import net.hamza.reservationsystem.model.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for Reservation entity operations.
 * Contains critical queries for availability checking with pessimistic locking.
 */
@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /**
     * Find overlapping reservations for a resource WITHOUT locking.
     * Use for read-only availability checks.
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.resource.id = :resourceId
            AND r.status IN ('PENDING', 'CONFIRMED')
            AND r.startTime < :endTime
            AND r.endTime > :startTime
            """)
    List<Reservation> findOverlappingReservations(
            @Param("resourceId") Long resourceId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * Find overlapping reservations WITH PESSIMISTIC WRITE LOCK.
     * Use this when actually creating a reservation to prevent race conditions.
     * The lock ensures that no other transaction can read/modify overlapping
     * reservations
     * until this transaction completes.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.resource.id = :resourceId
            AND r.status IN ('PENDING', 'CONFIRMED')
            AND r.startTime < :endTime
            AND r.endTime > :startTime
            """)
    List<Reservation> findOverlappingReservationsWithLock(
            @Param("resourceId") Long resourceId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * Count active reservations for a user.
     * Used to enforce per-user reservation limits.
     */
    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.user.id = :userId
            AND r.status IN ('PENDING', 'CONFIRMED')
            AND r.endTime > :now
            """)
    long countActiveReservationsByUser(
            @Param("userId") Long userId,
            @Param("now") LocalDateTime now);

    /**
     * Find all reservations for a specific user.
     */
    List<Reservation> findByUserId(Long userId);

    /**
     * Find reservations by user and status.
     */
    List<Reservation> findByUserIdAndStatus(Long userId, ReservationStatus status);

    /**
     * Find all reservations for a specific resource.
     */
    List<Reservation> findByResourceId(Long resourceId);

    /**
     * Find reservations by resource and status.
     */
    List<Reservation> findByResourceIdAndStatus(Long resourceId, ReservationStatus status);

    /**
     * Find all reservations by status.
     */
    List<Reservation> findByStatus(ReservationStatus status);

    /**
     * Find reservations for a resource within a time range.
     * Useful for calendar views.
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.resource.id = :resourceId
            AND r.startTime >= :from
            AND r.endTime <= :to
            ORDER BY r.startTime
            """)
    List<Reservation> findByResourceIdAndTimeRange(
            @Param("resourceId") Long resourceId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /**
     * Find all confirmed reservations that have ended and should be marked as
     * completed.
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.status = 'CONFIRMED'
            AND r.endTime < :now
            """)
    List<Reservation> findCompletableReservations(@Param("now") LocalDateTime now);
}
