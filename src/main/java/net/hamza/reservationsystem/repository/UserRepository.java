package net.hamza.reservationsystem.repository;


import net.hamza.reservationsystem.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for User entity operations.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Find a user by their email address.
     */
    Optional<User> findByEmail(String email);

    /**
     * Check if a user with the given email already exists.
     */
    boolean existsByEmail(String email);

    /**
     * Check if a user with the given email exists, excluding a specific user ID.
     * Useful for update validation.
     */
    boolean existsByEmailAndIdNot(String email, Long id);
}
