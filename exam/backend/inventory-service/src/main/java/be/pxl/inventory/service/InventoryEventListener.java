package be.pxl.inventory.service;

import be.pxl.inventory.dto.event.IngredientCreatedEvent;
import be.pxl.inventory.dto.event.OrderCancelledEvent;
import be.pxl.inventory.dto.event.OrderConfirmedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class InventoryEventListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventListener.class);

    private final InventoryService inventoryService;

    public InventoryEventListener(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @RabbitListener(queues = "inventory.ingredient.created")
    public void onIngredientCreated(IngredientCreatedEvent event) {
        log.info("Nieuw ingrediënt ontvangen: {}", event.name());
        inventoryService.createStockItem(event);
    }

    @RabbitListener(queues = "inventory.order.confirmed")
    public void onOrderConfirmed(OrderConfirmedEvent event) {
        log.info("Bestelling {} bevestigd, voorraad reserveren", event.orderId());
        inventoryService.reserveForOrder(event);
    }

    @RabbitListener(queues = "inventory.order.cancelled")
    public void onOrderCancelled(OrderCancelledEvent event) {
        log.info("Bestelling {} geannuleerd, voorraad vrijgeven", event.orderId());
        inventoryService.releaseForOrder(event);
    }
}