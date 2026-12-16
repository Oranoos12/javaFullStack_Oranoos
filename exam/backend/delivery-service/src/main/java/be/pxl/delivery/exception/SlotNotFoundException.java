package be.pxl.delivery.exception;

public class SlotNotFoundException extends RuntimeException {

    public SlotNotFoundException(Long id) {
        super("Leverslot met id " + id + " bestaat niet.");
    }
}
