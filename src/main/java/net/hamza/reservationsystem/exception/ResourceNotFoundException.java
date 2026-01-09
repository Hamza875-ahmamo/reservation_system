package net.hamza.reservationsystem.exception;


/**
 * Exception thrown when a requested resource (user, resource, reservation) is
 * not found.
 */
public class ResourceNotFoundException extends BusinessExeception {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String entityName, Long id) {
        super(String.format("%s with ID %d not found", entityName, id));
    }}