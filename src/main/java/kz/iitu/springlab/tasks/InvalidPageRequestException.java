package kz.iitu.springlab.tasks;

public class InvalidPageRequestException extends RuntimeException {
    public InvalidPageRequestException(String message) { super(message); }
}
