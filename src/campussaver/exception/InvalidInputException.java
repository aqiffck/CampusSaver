package campussaver.exception;

/** Throw when user input breaks a rule (bad amount, bad date, duplicate name, empty text). */
public class InvalidInputException extends IllegalArgumentException {
    public InvalidInputException(String message) {
        super(message);
    }
}