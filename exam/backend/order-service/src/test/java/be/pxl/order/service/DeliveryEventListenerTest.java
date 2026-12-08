package be.pxl.order.service;

import be.pxl.order.dto.event.DeliveryStartedEvent;
import be.pxl.order.dto.event.OrderDeliveredEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DeliveryEventListenerTest {

    @Mock
    private OrderService orderService;

    @InjectMocks
    private DeliveryEventListener listener;

    @Test
    void onDeliveryStarted_marksAllOrdersInDelivery() {
        listener.onDeliveryStarted(new DeliveryStartedEvent(3L, List.of(1L, 2L)));

        verify(orderService).markInDelivery(List.of(1L, 2L));
    }

    @Test
    void onOrderDelivered_marksOrderDelivered() {
        listener.onOrderDelivered(new OrderDeliveredEvent(5L));

        verify(orderService).markDelivered(5L);
    }
}
