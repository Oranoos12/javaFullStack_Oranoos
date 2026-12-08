package be.pxl.order.dto.event;

import be.pxl.order.dto.client.OrderItem;

import java.util.List;

public record OrderConfirmedEvent(
        Long orderId,
        String customerId,
        Long slotId,
        String address,
        int persons,
        List<OrderItem> items
) {
}
