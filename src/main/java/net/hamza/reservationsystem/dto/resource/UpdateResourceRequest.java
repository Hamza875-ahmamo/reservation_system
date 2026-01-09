package net.hamza.reservationsystem.dto.resource;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import net.hamza.reservationsystem.model.enums.ResourceType;

/**
 * DTO for updating an existing resource.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateResourceRequest {

    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    private String name;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    private ResourceType type;

    @Positive(message = "Capacity must be a positive number")
    private Integer capacity;
}
