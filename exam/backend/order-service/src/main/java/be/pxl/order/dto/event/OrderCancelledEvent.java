package be.pxl.order.dto.event;

public record OrderCancelledEvent(Long orderId, String customerId, Long slotId) {
}
