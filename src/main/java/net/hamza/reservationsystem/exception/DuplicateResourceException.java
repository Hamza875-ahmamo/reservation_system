package net.hamza.reservationsystem.exception;

public class DuplicateResourceException extends BusinessExeception {
    public DuplicateResourceException(String message) {
        super(message);
    }
    public DuplicateResourceException(String field, String value) {
        super(String.format("A record with %s '%s' already exists", field, value));
    }
}
