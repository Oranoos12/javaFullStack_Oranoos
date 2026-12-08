package be.pxl.delivery.dto.event;

public record OrderCancelledEvent(Long orderId, String customerId, Long slotId) {
}
