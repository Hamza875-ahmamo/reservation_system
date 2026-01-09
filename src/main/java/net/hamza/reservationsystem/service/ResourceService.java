package net.hamza.reservationsystem.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.hamza.reservationsystem.dto.resource.CreateResourceRequest;
import net.hamza.reservationsystem.dto.resource.ResourceResponse;
import net.hamza.reservationsystem.dto.resource.UpdateResourceRequest;
import net.hamza.reservationsystem.exception.DuplicateResourceException;
import net.hamza.reservationsystem.exception.ResourceNotFoundException;
import net.hamza.reservationsystem.model.Resource;
import net.hamza.reservationsystem.model.enums.ResourceType;
import net.hamza.reservationsystem.repository.ResourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service for managing resources.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class ResourceService {

    private final ResourceRepository resourceRepository;

    /**
     * Create a new resource.
     */
    public ResourceResponse createResource(CreateResourceRequest request) {
        log.info("Creating resource: {}", request.getName());

        // Check for duplicate name
        if (resourceRepository.existsByName(request.getName())) {
            throw new DuplicateResourceException("name", request.getName());
        }

        Resource resource = Resource.builder()
                .name(request.getName())
                .description(request.getDescription())
                .type(request.getType())
                .capacity(request.getCapacity())
                .active(true)
                .build();

        Resource savedResource = resourceRepository.save(resource);
        log.info("Created resource with ID: {}", savedResource.getId());

        return ResourceResponse.fromEntity(savedResource);
    }

    /**
     * Get all active resources.
     */
    @Transactional(readOnly = true)
    public List<ResourceResponse> getAllActiveResources() {
        log.debug("Fetching all active resources");
        return resourceRepository.findByActiveTrue().stream()
                .map(ResourceResponse::fromEntity)
                .toList();
    }

    /**
     * Get all resources by type.
     */
    @Transactional(readOnly = true)
    public List<ResourceResponse> getResourcesByType(ResourceType type) {
        log.debug("Fetching resources of type: {}", type);
        return resourceRepository.findByTypeAndActiveTrue(type).stream()
                .map(ResourceResponse::fromEntity)
                .toList();
    }

    /**
     * Get a resource by ID.
     */
    @Transactional(readOnly = true)
    public ResourceResponse getResourceById(Long id) {
        log.debug("Fetching resource with ID: {}", id);
        Resource resource = findResourceById(id);
        return ResourceResponse.fromEntity(resource);
    }

    /**
     * Update a resource.
     */
    public ResourceResponse updateResource(Long id, UpdateResourceRequest request) {
        log.info("Updating resource with ID: {}", id);

        Resource resource = findResourceById(id);

        // Check for duplicate name if it's being changed
        if (request.getName() != null && !request.getName().equals(resource.getName())) {
            if (resourceRepository.existsByNameAndIdNot(request.getName(), id)) {
                throw new DuplicateResourceException("name", request.getName());
            }
            resource.setName(request.getName());
        }

        if (request.getDescription() != null) {
            resource.setDescription(request.getDescription());
        }

        if (request.getType() != null) {
            resource.setType(request.getType());
        }

        if (request.getCapacity() != null) {
            resource.setCapacity(request.getCapacity());
        }

        Resource savedResource = resourceRepository.save(resource);
        log.info("Updated resource with ID: {}", savedResource.getId());

        return ResourceResponse.fromEntity(savedResource);
    }

    /**
     * Soft delete a resource (set active = false).
     */
    public void deleteResource(Long id) {
        log.info("Soft deleting resource with ID: {}", id);

        Resource resource = findResourceById(id);
        resource.setActive(false);
        resourceRepository.save(resource);

        log.info("Soft deleted resource with ID: {}", id);
    }

    /**
     * Find resource entity by ID.
     * Package-private for use by other services.
     */
    public Resource findResourceById(Long id) {
        return resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resource", id));
    }
}