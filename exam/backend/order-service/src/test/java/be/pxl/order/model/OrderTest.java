package be.pxl.order.model;

import be.pxl.order.exception.OrderNotCancellableException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderTest {

    private Order orderWithStatus(OrderStatus status) {
        Order order = new Order();
        order.setId(1L);
        order.setStatus(status);
        return order;
    }

    @Test
    void newOrder_startsAsPlaced() {
        assertEquals(OrderStatus.PLACED, new Order().getStatus());
    }

    @Test
    void confirm_placedOrder_becomesConfirmed() {
        Order order = orderWithStatus(OrderStatus.PLACED);

        order.confirm();

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
    }

    @Test
    void confirm_cancelledOrder_staysCancelled() {
        Order order = orderWithStatus(OrderStatus.CANCELLED);

        order.confirm();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void cancel_placedOrder_becomesCancelled() {
        Order order = orderWithStatus(OrderStatus.PLACED);

        order.cancel();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void cancel_confirmedOrder_becomesCancelled() {
        Order order = orderWithStatus(OrderStatus.CONFIRMED);

        order.cancel();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void cancel_orderInDelivery_throwsAndKeepsStatus() {
        Order order = orderWithStatus(OrderStatus.IN_DELIVERY);

        assertThrows(OrderNotCancellableException.class, order::cancel);

        assertEquals(OrderStatus.IN_DELIVERY, order.getStatus());
    }

    @Test
    void cancel_deliveredOrder_throws() {
        Order order = orderWithStatus(OrderStatus.DELIVERED);

        OrderNotCancellableException exception = assertThrows(OrderNotCancellableException.class, order::cancel);

        assertEquals("Bestelling 1 kan niet meer geannuleerd worden, status is DELIVERED.", exception.getMessage());
    }

    @Test
    void cancel_cancelledOrder_throws() {
        Order order = orderWithStatus(OrderStatus.CANCELLED);

        assertThrows(OrderNotCancellableException.class, order::cancel);
    }

    @Test
    void markInDelivery_confirmedOrder_becomesInDelivery() {
        Order order = orderWithStatus(OrderStatus.CONFIRMED);

        order.markInDelivery();

        assertEquals(OrderStatus.IN_DELIVERY, order.getStatus());
    }

    @Test
    void markInDelivery_cancelledOrder_staysCancelled() {
        Order order = orderWithStatus(OrderStatus.CANCELLED);

        order.markInDelivery();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void markDelivered_orderInDelivery_becomesDelivered() {
        Order order = orderWithStatus(OrderStatus.IN_DELIVERY);

        order.markDelivered();

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
    }

    @Test
    void markDelivered_confirmedOrder_becomesDelivered() {
        Order order = orderWithStatus(OrderStatus.CONFIRMED);

        order.markDelivered();

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
    }

    @Test
    void markDelivered_cancelledOrder_staysCancelled() {
        Order order = orderWithStatus(OrderStatus.CANCELLED);

        order.markDelivered();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void address_toText_returnsOneLine() {
        Address address = new Address("Elfde-Liniestraat", "24", "3500", "Hasselt");

        assertEquals("Elfde-Liniestraat 24, 3500 Hasselt", address.toText());
    }
}
