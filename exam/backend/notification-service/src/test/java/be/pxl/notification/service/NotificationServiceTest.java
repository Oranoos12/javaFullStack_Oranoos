package be.pxl.notification.service;

import be.pxl.notification.dto.event.OrderCancelledEvent;
import be.pxl.notification.dto.event.OrderConfirmedEvent;
import be.pxl.notification.dto.event.OrderDeliveredEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationServiceTest {

    private final NotificationService notificationService = new NotificationService();

    @Test
    void orderConfirmed_mentionsCustomerOrderPersonsAndAddress() {
        String message = notificationService.orderConfirmed(
                new OrderConfirmedEvent(42L, "klant-1", 7L, "Elfde-Liniestraat 24, 3500 Hasselt", 2));

        assertEquals("Beste klant-1, je bestelling 42 voor 2 personen is bevestigd. "
                + "We leveren op Elfde-Liniestraat 24, 3500 Hasselt.", message);
    }

    @Test
    void orderCancelled_mentionsCustomerAndOrder() {
        String message = notificationService.orderCancelled(new OrderCancelledEvent(42L, "klant-1", 7L));

        assertEquals("Beste klant-1, je bestelling 42 is geannuleerd.", message);
    }

    @Test
    void orderDelivered_mentionsOrder() {
        String message = notificationService.orderDelivered(new OrderDeliveredEvent(42L));

        assertEquals("Je bestelling 42 is geleverd. Smakelijk!", message);
    }
}
