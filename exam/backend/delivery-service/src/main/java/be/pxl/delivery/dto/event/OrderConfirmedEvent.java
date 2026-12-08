package be.pxl.delivery.dto.event;

public record OrderConfirmedEvent(
        Long orderId,
        String customerId,
        Long slotId,
        String address,
        int persons
) {
}
