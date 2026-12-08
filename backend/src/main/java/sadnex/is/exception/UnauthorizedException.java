package sadnex.is.exception;

public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException() {
        super("Sign in to use the system");
    }

    public UnauthorizedException(String message) {
        super(message);
    }
}
