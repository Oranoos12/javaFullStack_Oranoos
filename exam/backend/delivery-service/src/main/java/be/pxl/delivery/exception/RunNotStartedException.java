package be.pxl.delivery.exception;

public class RunNotStartedException extends RuntimeException {

    public RunNotStartedException(Long id) {
        super("Rit " + id + " is nog niet gestart. Start eerst de rit.");
    }
}
