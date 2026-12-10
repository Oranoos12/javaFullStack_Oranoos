package be.pxl.delivery.service;

import be.pxl.delivery.dto.event.OrderCancelledEvent;
import be.pxl.delivery.dto.event.OrderConfirmedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrderEventListenerTest {

    @Mock
    private DeliveryService deliveryService;

    @InjectMocks
    private OrderEventListener listener;

    @Test
    void onOrderConfirmed_plansOrder() {
        OrderConfirmedEvent event = new OrderConfirmedEvent(42L, "klant-1", 7L, "Straat 1", 2);

        listener.onOrderConfirmed(event);

        verify(deliveryService).planOrder(event);
    }

    @Test
    void onOrderCancelled_cancelsOrder() {
        OrderCancelledEvent event = new OrderCancelledEvent(42L, "klant-1", 7L);

        listener.onOrderCancelled(event);

        verify(deliveryService).cancelOrder(event);
    }
}
