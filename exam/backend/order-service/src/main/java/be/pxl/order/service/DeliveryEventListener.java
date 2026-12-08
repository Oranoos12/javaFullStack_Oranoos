package be.pxl.order.service;

import be.pxl.order.dto.event.DeliveryStartedEvent;
import be.pxl.order.dto.event.OrderDeliveredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class DeliveryEventListener {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEventListener.class);

    private final OrderService orderService;

    public DeliveryEventListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = "order.delivery.started")
    public void onDeliveryStarted(DeliveryStartedEvent event) {
        log.info("Rit {} gestart met {} bestellingen", event.runId(), event.orderIds().size());
        orderService.markInDelivery(event.orderIds());
    }

    @RabbitListener(queues = "order.delivery.completed")
    public void onOrderDelivered(OrderDeliveredEvent event) {
        log.info("Bestelling {} geleverd volgens delivery-service", event.orderId());
        orderService.markDelivered(event.orderId());
    }
}