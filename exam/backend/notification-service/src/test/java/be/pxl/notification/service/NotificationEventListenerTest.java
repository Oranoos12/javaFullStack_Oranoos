package be.pxl.notification.service;

import be.pxl.notification.dto.event.OrderCancelledEvent;
import be.pxl.notification.dto.event.OrderConfirmedEvent;
import be.pxl.notification.dto.event.OrderDeliveredEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationEventListener listener;

    @Test
    void onOrderConfirmed_sendsConfirmation() {
        OrderConfirmedEvent event = new OrderConfirmedEvent(42L, "klant-1", 7L, "Straat 1", 2);

        listener.onOrderConfirmed(event);

        verify(notificationService).orderConfirmed(event);
    }

    @Test
    void onOrderCancelled_sendsCancellation() {
        OrderCancelledEvent event = new OrderCancelledEvent(42L, "klant-1", 7L);

        listener.onOrderCancelled(event);

        verify(notificationService).orderCancelled(event);
    }

    @Test
    void onOrderDelivered_sendsDeliveryMessage() {
        OrderDeliveredEvent event = new OrderDeliveredEvent(42L);

        listener.onOrderDelivered(event);

        verify(notificationService).orderDelivered(event);
    }
}
