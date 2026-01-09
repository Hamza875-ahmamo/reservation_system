package net.hamza.reservationsystem.exception;

public abstract class BusinessExeception extends RuntimeException {
    public BusinessExeception(String message) {
        super(message);
    }
    public BusinessExeception(String message, Throwable cause) {
        super(message, cause);
    }
}
