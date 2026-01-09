package service;

import net.hamza.reservationsystem.config.ReservationProperties;
import net.hamza.reservationsystem.dto.reservation.CreateReservationRequest;
import net.hamza.reservationsystem.dto.reservation.ReservationResponse;
import net.hamza.reservationsystem.exception.BusinessRuleViolationException;
import net.hamza.reservationsystem.exception.ReservationConflictException;
import net.hamza.reservationsystem.exception.ResourceNotFoundException;
import net.hamza.reservationsystem.model.Reservation;
import net.hamza.reservationsystem.model.Resource;
import net.hamza.reservationsystem.model.User;
import net.hamza.reservationsystem.model.enums.ReservationStatus;
import net.hamza.reservationsystem.model.enums.ResourceType;
import net.hamza.reservationsystem.repository.ReservationRepository;
import net.hamza.reservationsystem.service.ReservationService;
import net.hamza.reservationsystem.service.ResourceService;
import net.hamza.reservationsystem.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ReservationService.
 * Tests business logic without database interaction.
 */
@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private UserService userService;

    @Mock
    private ResourceService resourceService;

    @Mock
    private ReservationProperties properties;

    @InjectMocks
    private ReservationService reservationService;

    private User testUser;
    private Resource testResource;
    private LocalDateTime futureStart;
    private LocalDateTime futureEnd;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .name("Test User")
                .email("test@example.com")
                .build();

        testResource = Resource.builder()
                .id(1L)
                .name("Conference Room A")
                .type(ResourceType.ROOM)
                .active(true)
                .build();

        futureStart = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0);
        futureEnd = futureStart.plusHours(2);

        // Default property values
        lenient().when(properties.getMaxActivePerUser()).thenReturn(5);
        lenient().when(properties.getMaxAdvanceDays()).thenReturn(30);
        lenient().when(properties.getMinDurationMinutes()).thenReturn(30);
        lenient().when(properties.getMaxDurationHours()).thenReturn(8);
        lenient().when(properties.getCancellationBufferHours()).thenReturn(1);
    }

    @Nested
    @DisplayName("Create Reservation Tests")
    class CreateReservationTests {

        @Test
        @DisplayName("Should create reservation successfully when no conflicts")
        void shouldCreateReservationSuccessfully() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureStart)
                    .endTime(futureEnd)
                    .notes("Team meeting")
                    .build();

            Reservation savedReservation = Reservation.builder()
                    .id(1L)
                    .user(testUser)
                    .resource(testResource)
                    .startTime(futureStart)
                    .endTime(futureEnd)
                    .status(ReservationStatus.PENDING)
                    .notes("Team meeting")
                    .build();

            when(userService.findUserById(1L)).thenReturn(testUser);
            when(resourceService.findResourceById(1L)).thenReturn(testResource);
            when(reservationRepository.countActiveReservationsByUser(eq(1L), any())).thenReturn(0L);
            when(reservationRepository.findOverlappingReservationsWithLock(eq(1L), any(), any()))
                    .thenReturn(Collections.emptyList());
            when(reservationRepository.save(any(Reservation.class))).thenReturn(savedReservation);

            // When
            ReservationResponse response = reservationService.createReservation(request);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1L);
            assertThat(response.getStatus()).isEqualTo(ReservationStatus.PENDING);
            verify(reservationRepository).save(any(Reservation.class));
        }

        @Test
        @DisplayName("Should reject reservation when resource has conflict")
        void shouldRejectReservationWhenConflictExists() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureStart)
                    .endTime(futureEnd)
                    .build();

            Reservation existingReservation = Reservation.builder()
                    .id(99L)
                    .startTime(futureStart.minusMinutes(30))
                    .endTime(futureEnd.minusMinutes(30))
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            when(userService.findUserById(1L)).thenReturn(testUser);
            when(resourceService.findResourceById(1L)).thenReturn(testResource);
            when(reservationRepository.countActiveReservationsByUser(eq(1L), any())).thenReturn(0L);
            when(reservationRepository.findOverlappingReservationsWithLock(eq(1L), any(), any()))
                    .thenReturn(List.of(existingReservation));

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(ReservationConflictException.class)
                    .hasMessageContaining("already reserved");
        }

        @Test
        @DisplayName("Should reject reservation when user exceeds limit")
        void shouldRejectReservationWhenUserExceedsLimit() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureStart)
                    .endTime(futureEnd)
                    .build();

            when(userService.findUserById(1L)).thenReturn(testUser);
            when(resourceService.findResourceById(1L)).thenReturn(testResource);
            when(reservationRepository.countActiveReservationsByUser(eq(1L), any())).thenReturn(5L);

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("maximum limit");
        }

        @Test
        @DisplayName("Should reject reservation when resource is inactive")
        void shouldRejectReservationWhenResourceInactive() {
            // Given
            testResource.setActive(false);
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureStart)
                    .endTime(futureEnd)
                    .build();

            when(userService.findUserById(1L)).thenReturn(testUser);
            when(resourceService.findResourceById(1L)).thenReturn(testResource);

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("inactive resource");
        }

        @Test
        @DisplayName("Should reject reservation when duration is too short")
        void shouldRejectReservationWhenDurationTooShort() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureStart)
                    .endTime(futureStart.plusMinutes(15)) // Only 15 minutes
                    .build();

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("at least");
        }

        @Test
        @DisplayName("Should reject reservation when duration is too long")
        void shouldRejectReservationWhenDurationTooLong() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureStart)
                    .endTime(futureStart.plusHours(10)) // 10 hours
                    .build();

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("cannot exceed");
        }

        @Test
        @DisplayName("Should reject reservation when too far in advance")
        void shouldRejectReservationWhenTooFarInAdvance() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(LocalDateTime.now().plusDays(60))
                    .endTime(LocalDateTime.now().plusDays(60).plusHours(2))
                    .build();

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("days in advance");
        }

        @Test
        @DisplayName("Should reject reservation when end time is before start time")
        void shouldRejectReservationWhenEndBeforeStart() {
            // Given
            CreateReservationRequest request = CreateReservationRequest.builder()
                    .userId(1L)
                    .resourceId(1L)
                    .startTime(futureEnd)
                    .endTime(futureStart)
                    .build();

            // When/Then
            assertThatThrownBy(() -> reservationService.createReservation(request))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("after start time");
        }
    }

    @Nested
    @DisplayName("Confirm Reservation Tests")
    class ConfirmReservationTests {

        @Test
        @DisplayName("Should confirm pending reservation")
        void shouldConfirmPendingReservation() {
            // Given
            Reservation reservation = Reservation.builder()
                    .id(1L)
                    .user(testUser)
                    .resource(testResource)
                    .startTime(futureStart)
                    .endTime(futureEnd)
                    .status(ReservationStatus.PENDING)
                    .build();

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            when(reservationRepository.save(any())).thenReturn(reservation);

            // When
            ReservationResponse response = reservationService.confirmReservation(1L);

            // Then
            assertThat(response.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        }

        @Test
        @DisplayName("Should reject confirming non-pending reservation")
        void shouldRejectConfirmingNonPendingReservation() {
            // Given
            Reservation reservation = Reservation.builder()
                    .id(1L)
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));

            // When/Then
            assertThatThrownBy(() -> reservationService.confirmReservation(1L))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("PENDING");
        }
    }

    @Nested
    @DisplayName("Cancel Reservation Tests")
    class CancelReservationTests {

        @Test
        @DisplayName("Should cancel reservation within buffer period")
        void shouldCancelReservationWithinBuffer() {
            // Given
            Reservation reservation = Reservation.builder()
                    .id(1L)
                    .user(testUser)
                    .resource(testResource)
                    .startTime(LocalDateTime.now().plusHours(5))
                    .endTime(LocalDateTime.now().plusHours(7))
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));
            when(reservationRepository.save(any())).thenReturn(reservation);

            // When
            ReservationResponse response = reservationService.cancelReservation(1L);

            // Then
            assertThat(response.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        }

        @Test
        @DisplayName("Should reject cancelling too close to start time")
        void shouldRejectCancellingTooCloseToStart() {
            // Given
            Reservation reservation = Reservation.builder()
                    .id(1L)
                    .startTime(LocalDateTime.now().plusMinutes(30))
                    .endTime(LocalDateTime.now().plusHours(2))
                    .status(ReservationStatus.CONFIRMED)
                    .build();

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));

            // When/Then
            assertThatThrownBy(() -> reservationService.cancelReservation(1L))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("hour");
        }

        @Test
        @DisplayName("Should reject cancelling already cancelled reservation")
        void shouldRejectCancellingAlreadyCancelled() {
            // Given
            Reservation reservation = Reservation.builder()
                    .id(1L)
                    .status(ReservationStatus.CANCELLED)
                    .build();

            when(reservationRepository.findById(1L)).thenReturn(Optional.of(reservation));

            // When/Then
            assertThatThrownBy(() -> reservationService.cancelReservation(1L))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("already cancelled");
        }
    }

    @Nested
    @DisplayName("Get Reservation Tests")
    class GetReservationTests {

        @Test
        @DisplayName("Should throw exception when reservation not found")
        void shouldThrowWhenReservationNotFound() {
            // Given
            when(reservationRepository.findById(999L)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> reservationService.getReservationById(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Reservation");
        }
    }
}
