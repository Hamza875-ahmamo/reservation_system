package net.hamza.reservationsystem.repository;

import net.hamza.reservationsystem.model.Resource;
import net.hamza.reservationsystem.model.enums.ResourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for Resource entity operations.
 */
@Repository
public interface ResourceRepository extends JpaRepository<Resource, Long> {

    /**
     * Find all active resources.
     */
    List<Resource> findByActiveTrue();

    /**
     * Find active resources by type.
     */
    List<Resource> findByTypeAndActiveTrue(ResourceType type);

    /**
     * Find all resources by type (including inactive).
     */
    List<Resource> findByType(ResourceType type);

    /**
     * Check if a resource with the given name already exists.
     */
    boolean existsByName(String name);

    /**
     * Check if a resource with the given name exists, excluding a specific ID.
     */
    boolean existsByNameAndIdNot(String name, Long id);
}
