package be.pxl.notification.service;

import be.pxl.notification.dto.event.OrderCancelledEvent;
import be.pxl.notification.dto.event.OrderConfirmedEvent;
import be.pxl.notification.dto.event.OrderDeliveredEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class NotificationEventListener {

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = "notification.order.confirmed")
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        notificationService.orderConfirmed(event);
    }

    @RabbitListener(queues = "notification.order.cancelled")
    public void onOrderCancelled(OrderCancelledEvent event) {
        notificationService.orderCancelled(event);
    }

    @RabbitListener(queues = "notification.delivery.completed")
    public void onOrderDelivered(OrderDeliveredEvent event) {
        notificationService.orderDelivered(event);
    }
}