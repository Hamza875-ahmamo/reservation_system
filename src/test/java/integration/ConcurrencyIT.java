package integration;

import net.hamza.reservationsystem.dto.reservation.CreateReservationRequest;
import net.hamza.reservationsystem.dto.reservation.ReservationResponse;
import net.hamza.reservationsystem.exception.ReservationConflictException;
import net.hamza.reservationsystem.model.Resource;
import net.hamza.reservationsystem.model.User;
import net.hamza.reservationsystem.model.enums.ResourceType;
import net.hamza.reservationsystem.repository.ReservationRepository;
import net.hamza.reservationsystem.repository.ResourceRepository;
import net.hamza.reservationsystem.repository.UserRepository;
import net.hamza.reservationsystem.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Concurrency tests for the reservation system.
 * Tests that concurrent reservation attempts are handled correctly.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ConcurrencyIT {

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResourceRepository resourceRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    private Resource testResource;
    private List<User> testUsers;
    private LocalDateTime slotStart;
    private LocalDateTime slotEnd;

    @BeforeEach
    void setUp() {
        // Clear previous test data
        reservationRepository.deleteAll();
        userRepository.deleteAll();
        resourceRepository.deleteAll();

        // Create a shared resource
        testResource = resourceRepository.save(Resource.builder()
                .name("Shared Conference Room")
                .type(ResourceType.ROOM)
                .active(true)
                .build());

        // Create multiple test users
        testUsers = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            User user = userRepository.save(User.builder()
                    .name("User " + i)
                    .email("user" + i + "@test.com")
                    .build());
            testUsers.add(user);
        }

        // Define a time slot for concurrent booking attempts
        slotStart = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0).withSecond(0).withNano(0);
        slotEnd = slotStart.plusHours(2);
    }

    @Test
    @DisplayName("Should allow only one reservation when multiple users try to book same slot")
    void shouldAllowOnlyOneReservationForSameSlot() throws InterruptedException {
        int numThreads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Exception> exceptions = new CopyOnWriteArrayList<>();

        // Submit concurrent reservation attempts
        for (int i = 0; i < numThreads; i++) {
            final int userId = i;
            executor.submit(() -> {
                try {
                    // Wait for all threads to be ready
                    startLatch.await();

                    CreateReservationRequest request = CreateReservationRequest.builder()
                            .userId(testUsers.get(userId).getId())
                            .resourceId(testResource.getId())
                            .startTime(slotStart)
                            .endTime(slotEnd)
                            .notes("Concurrent booking attempt " + userId)
                            .build();

                    reservationService.createReservation(request);
                    successCount.incrementAndGet();

                } catch (ReservationConflictException e) {
                    conflictCount.incrementAndGet();
                } catch (Exception e) {
                    exceptions.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // Release all threads at once
        startLatch.countDown();

        // Wait for all threads to complete
        boolean completed = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // Assertions
        assertThat(completed).isTrue();
        assertThat(exceptions).isEmpty();

        // Exactly one should succeed, nine should fail with conflict
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(numThreads - 1);

        // Verify database state
        long reservationCount = reservationRepository.count();
        assertThat(reservationCount).isEqualTo(1);
    }

    @Test
    @DisplayName("Should allow concurrent reservations for different time slots")
    void shouldAllowConcurrentReservationsForDifferentSlots() throws InterruptedException {
        int numThreads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        List<Exception> exceptions = new CopyOnWriteArrayList<>();

        // Submit concurrent reservation attempts for different time slots
        for (int i = 0; i < numThreads; i++) {
            final int offset = i;
            executor.submit(() -> {
                try {
                    startLatch.await();

                    // Each thread books a different time slot
                    LocalDateTime start = slotStart.plusHours(offset * 3);
                    LocalDateTime end = start.plusHours(2);

                    CreateReservationRequest request = CreateReservationRequest.builder()
                            .userId(testUsers.get(offset).getId())
                            .resourceId(testResource.getId())
                            .startTime(start)
                            .endTime(end)
                            .notes("Non-overlapping booking " + offset)
                            .build();

                    reservationService.createReservation(request);
                    successCount.incrementAndGet();

                } catch (Exception e) {
                    exceptions.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // All should succeed since they're non-overlapping
        assertThat(completed).isTrue();
        assertThat(exceptions).isEmpty();
        assertThat(successCount.get()).isEqualTo(numThreads);

        // Verify database state
        long reservationCount = reservationRepository.count();
        assertThat(reservationCount).isEqualTo(numThreads);
    }

    @Test
    @DisplayName("Should allow concurrent reservations for different resources")
    void shouldAllowConcurrentReservationsForDifferentResources() throws InterruptedException {
        // Create additional resources
        List<Resource> resources = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Resource resource = resourceRepository.save(Resource.builder()
                    .name("Resource " + i)
                    .type(ResourceType.EQUIPMENT)
                    .active(true)
                    .build());
            resources.add(resource);
        }

        int numThreads = 5;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        List<Exception> exceptions = new CopyOnWriteArrayList<>();

        // Submit concurrent reservation attempts for different resources, same time
        for (int i = 0; i < numThreads; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();

                    CreateReservationRequest request = CreateReservationRequest.builder()
                            .userId(testUsers.get(index).getId())
                            .resourceId(resources.get(index).getId())
                            .startTime(slotStart)
                            .endTime(slotEnd)
                            .notes("Different resource booking " + index)
                            .build();

                    reservationService.createReservation(request);
                    successCount.incrementAndGet();

                } catch (Exception e) {
                    exceptions.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // All should succeed since they're for different resources
        assertThat(completed).isTrue();
        assertThat(exceptions).isEmpty();
        assertThat(successCount.get()).isEqualTo(numThreads);
    }
}
