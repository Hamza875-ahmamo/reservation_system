package controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import net.hamza.reservationsystem.controller.ReservationController;
import net.hamza.reservationsystem.dto.reservation.CreateReservationRequest;
import net.hamza.reservationsystem.dto.reservation.ReservationResponse;
import net.hamza.reservationsystem.exception.GlobalExceptionHandler;
import net.hamza.reservationsystem.exception.ReservationConflictException;
import net.hamza.reservationsystem.exception.ResourceNotFoundException;
import net.hamza.reservationsystem.model.enums.ReservationStatus;
import net.hamza.reservationsystem.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for ReservationController.
 * Tests HTTP endpoints and response codes.
 */
@ExtendWith(MockitoExtension.class)
class ReservationControllerTest {

    @Mock
    private ReservationService reservationService;

    @InjectMocks
    private ReservationController reservationController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(reservationController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("POST /api/reservations - Should return 201 when reservation created")
    void shouldReturn201WhenReservationCreated() throws Exception {
        // Given
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(2);

        CreateReservationRequest request = CreateReservationRequest.builder()
                .userId(1L)
                .resourceId(1L)
                .startTime(start)
                .endTime(end)
                .build();

        ReservationResponse response = ReservationResponse.builder()
                .id(1L)
                .userId(1L)
                .userName("Test User")
                .resourceId(1L)
                .resourceName("Room A")
                .startTime(start)
                .endTime(end)
                .status(ReservationStatus.PENDING)
                .build();

        when(reservationService.createReservation(any())).thenReturn(response);

        // When/Then
        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("POST /api/reservations - Should return 409 when conflict exists")
    void shouldReturn409WhenConflictExists() throws Exception {
        // Given
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(2);

        CreateReservationRequest request = CreateReservationRequest.builder()
                .userId(1L)
                .resourceId(1L)
                .startTime(start)
                .endTime(end)
                .build();

        when(reservationService.createReservation(any()))
                .thenThrow(new ReservationConflictException(1L));

        // When/Then
        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    @Test
    @DisplayName("GET /api/reservations/{id} - Should return 200 when found")
    void shouldReturn200WhenReservationFound() throws Exception {
        // Given
        ReservationResponse response = ReservationResponse.builder()
                .id(1L)
                .userId(1L)
                .userName("Test User")
                .resourceId(1L)
                .resourceName("Room A")
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(2))
                .status(ReservationStatus.CONFIRMED)
                .build();

        when(reservationService.getReservationById(1L)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/reservations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("GET /api/reservations/{id} - Should return 404 when not found")
    void shouldReturn404WhenReservationNotFound() throws Exception {
        // Given
        when(reservationService.getReservationById(999L))
                .thenThrow(new ResourceNotFoundException("Reservation", 999L));

        // When/Then
        mockMvc.perform(get("/api/reservations/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("PUT /api/reservations/{id}/confirm - Should return 200 when confirmed")
    void shouldReturn200WhenConfirmed() throws Exception {
        // Given
        ReservationResponse response = ReservationResponse.builder()
                .id(1L)
                .status(ReservationStatus.CONFIRMED)
                .build();

        when(reservationService.confirmReservation(1L)).thenReturn(response);

        // When/Then
        mockMvc.perform(put("/api/reservations/1/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("PUT /api/reservations/{id}/cancel - Should return 200 when cancelled")
    void shouldReturn200WhenCancelled() throws Exception {
        // Given
        ReservationResponse response = ReservationResponse.builder()
                .id(1L)
                .status(ReservationStatus.CANCELLED)
                .build();

        when(reservationService.cancelReservation(1L)).thenReturn(response);

        // When/Then
        mockMvc.perform(put("/api/reservations/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}
