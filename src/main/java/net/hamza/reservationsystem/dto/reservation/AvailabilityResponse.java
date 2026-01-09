package net.hamza.reservationsystem.dto.reservation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO for resource availability response.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilityResponse {

    private Long resourceId;
    private String resourceName;
    private LocalDateTime queryStart;
    private LocalDateTime queryEnd;
    private boolean available;
    private List<TimeSlot> conflictingSlots;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimeSlot {
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Long reservationId;
    }
}
