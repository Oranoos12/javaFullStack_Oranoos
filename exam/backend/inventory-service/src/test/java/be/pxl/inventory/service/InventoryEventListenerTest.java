package be.pxl.inventory.service;

import be.pxl.inventory.dto.event.IngredientCreatedEvent;
import be.pxl.inventory.dto.event.OrderCancelledEvent;
import be.pxl.inventory.dto.event.OrderConfirmedEvent;
import be.pxl.inventory.dto.request.OrderItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InventoryEventListenerTest {

    @Mock
    private InventoryService inventoryService;

    @InjectMocks
    private InventoryEventListener listener;

    @Test
    void onIngredientCreated_createsStockItem() {
        IngredientCreatedEvent event = new IngredientCreatedEvent(3L, "Bloem", "g");

        listener.onIngredientCreated(event);

        verify(inventoryService).createStockItem(event);
    }

    @Test
    void onOrderConfirmed_reservesStock() {
        OrderConfirmedEvent event = new OrderConfirmedEvent(42L, "klant-1", 7L, "adres", 2, List.of(new OrderItem(1L, 600)));

        listener.onOrderConfirmed(event);

        verify(inventoryService).reserveForOrder(event);
    }

    @Test
    void onOrderCancelled_releasesStock() {
        OrderCancelledEvent event = new OrderCancelledEvent(42L, "klant-1", 7L);

        listener.onOrderCancelled(event);

        verify(inventoryService).releaseForOrder(event);
    }
}
