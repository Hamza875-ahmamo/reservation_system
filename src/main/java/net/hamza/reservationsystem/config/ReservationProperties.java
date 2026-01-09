package net.hamza.reservationsystem.config;



import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for business rules.
 * Values are loaded from application.properties.
 */
@Configuration
@ConfigurationProperties(prefix = "reservation")
@Data
public class ReservationProperties {

    /**
     * Maximum number of active reservations allowed per user.
     */
    private int maxActivePerUser = 5;

    /**
     * Maximum number of days in advance a reservation can be made.
     */
    private int maxAdvanceDays = 30;

    /**
     * Minimum duration of a reservation in minutes.
     */
    private int minDurationMinutes = 30;

    /**
     * Maximum duration of a reservation in hours.
     */
    private int maxDurationHours = 8;

    /**
     * Number of hours before reservation start when cancellation is no longer
     * allowed.
     */
    private int cancellationBufferHours = 1;
}

