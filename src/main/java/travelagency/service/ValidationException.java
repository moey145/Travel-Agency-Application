package travelagency.service;

/** The user entered something that can't be accepted. The message is written for them to read. */
public class ValidationException extends Exception {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
