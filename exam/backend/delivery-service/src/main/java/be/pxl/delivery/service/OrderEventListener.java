package be.pxl.delivery.service;

import be.pxl.delivery.dto.event.OrderCancelledEvent;
import be.pxl.delivery.dto.event.OrderConfirmedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final DeliveryService deliveryService;

    public OrderEventListener(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @RabbitListener(queues = "delivery.order.confirmed")
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        log.info("Bestelling {} bevestigd, levering inplannen", event.orderId());
        deliveryService.planOrder(event);
    }

    @RabbitListener(queues = "delivery.order.cancelled")
    public void onOrderCancelled(OrderCancelledEvent event) {
        log.info("Bestelling {} geannuleerd, plaats vrijgeven", event.orderId());
        deliveryService.cancelOrder(event);
    }
}