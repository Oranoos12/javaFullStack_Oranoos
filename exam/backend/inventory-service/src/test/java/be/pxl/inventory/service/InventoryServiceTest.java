package be.pxl.inventory.service;

import be.pxl.inventory.dto.event.IngredientCreatedEvent;
import be.pxl.inventory.dto.event.OrderCancelledEvent;
import be.pxl.inventory.dto.event.OrderConfirmedEvent;
import be.pxl.inventory.dto.request.AvailabilityRequest;
import be.pxl.inventory.dto.request.OrderItem;
import be.pxl.inventory.dto.request.ReplenishRequest;
import be.pxl.inventory.dto.response.AvailabilityResponse;
import be.pxl.inventory.dto.response.StockItemResponse;
import be.pxl.inventory.exception.ForbiddenException;
import be.pxl.inventory.exception.StockItemNotFoundException;
import be.pxl.inventory.model.Reservation;
import be.pxl.inventory.model.StockItem;
import be.pxl.inventory.repository.ReservationRepository;
import be.pxl.inventory.repository.StockItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private StockItemRepository stockItemRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @InjectMocks
    private InventoryService inventoryService;

    private StockItem createItem(Long ingredientId, String name, double available, double minimum) {
        StockItem item = new StockItem();
        item.setId(ingredientId + 100);
        item.setIngredientId(ingredientId);
        item.setIngredientName(name);
        item.setUnit("g");
        item.setQuantityAvailable(available);
        item.setMinimumLevel(minimum);
        return item;
    }

    private OrderConfirmedEvent confirmedEvent(List<OrderItem> items) {
        return new OrderConfirmedEvent(42L, "klant-1", 7L, "Elfde-Liniestraat 24, 3500 Hasselt", 2, items);
    }

    @Test
    void findAll_medewerker_returnsAllItems() {
        when(stockItemRepository.findAll()).thenReturn(List.of(
                createItem(1L, "Pasta", 1000, 500),
                createItem(2L, "Pesto", 100, 500)));

        List<StockItemResponse> result = inventoryService.findAll("MEDEWERKER");

        assertEquals(2, result.size());
        assertFalse(result.get(0).low());
        assertTrue(result.get(1).low());
    }

    @Test
    void findAll_notMedewerker_throwsForbidden() {
        ForbiddenException exception = assertThrows(ForbiddenException.class, () -> inventoryService.findAll("KLANT"));

        assertEquals("Enkel de rol MEDEWERKER mag dit doen.", exception.getMessage());
        verifyNoInteractions(stockItemRepository);
    }

    @Test
    void findLowStock_returnsOnlyItemsBelowMinimum() {
        when(stockItemRepository.findAll()).thenReturn(List.of(
                createItem(1L, "Pasta", 1000, 500),
                createItem(2L, "Pesto", 100, 500)));

        List<StockItemResponse> result = inventoryService.findLowStock("MEDEWERKER");

        assertEquals(1, result.size());
        assertEquals("Pesto", result.get(0).ingredientName());
    }

    @Test
    void findLowStock_notMedewerker_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> inventoryService.findLowStock(null));

        verifyNoInteractions(stockItemRepository);
    }

    @Test
    void replenish_existingItem_addsQuantityAndSaves() {
        when(stockItemRepository.findByIngredientId(1L)).thenReturn(Optional.of(createItem(1L, "Pasta", 200, 500)));
        when(stockItemRepository.save(any(StockItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StockItemResponse response = inventoryService.replenish("MEDEWERKER", 1L, new ReplenishRequest(800));

        ArgumentCaptor<StockItem> captor = ArgumentCaptor.forClass(StockItem.class);
        verify(stockItemRepository).save(captor.capture());
        assertEquals(1000, captor.getValue().getQuantityAvailable());
        assertEquals(1000, response.quantityAvailable());
        assertFalse(response.low());
    }

    @Test
    void replenish_unknownIngredient_throwsNotFoundAndNeverSaves() {
        when(stockItemRepository.findByIngredientId(99L)).thenReturn(Optional.empty());

        assertThrows(StockItemNotFoundException.class,
                () -> inventoryService.replenish("MEDEWERKER", 99L, new ReplenishRequest(100)));

        verify(stockItemRepository, never()).save(any());
    }

    @Test
    void replenish_notMedewerker_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> inventoryService.replenish("CHAUFFEUR", 1L, new ReplenishRequest(100)));

        verifyNoInteractions(stockItemRepository);
    }

    @Test
    void checkAvailability_enoughOfEverything_returnsAvailable() {
        when(stockItemRepository.findByIngredientId(1L)).thenReturn(Optional.of(createItem(1L, "Pasta", 1000, 500)));
        when(stockItemRepository.findByIngredientId(2L)).thenReturn(Optional.of(createItem(2L, "Pesto", 300, 500)));

        AvailabilityResponse response = inventoryService.checkAvailability(new AvailabilityRequest(List.of(
                new OrderItem(1L, 600), new OrderItem(2L, 300))));

        assertTrue(response.available());
        assertEquals("Voorraad is voldoende.", response.message());
    }

    @Test
    void checkAvailability_unknownIngredient_returnsNotAvailable() {
        when(stockItemRepository.findByIngredientId(9L)).thenReturn(Optional.empty());

        AvailabilityResponse response = inventoryService.checkAvailability(new AvailabilityRequest(List.of(new OrderItem(9L, 1))));

        assertFalse(response.available());
        assertEquals("Ingrediënt 9 is niet in voorraad.", response.message());
    }

    @Test
    void checkAvailability_tooLittleStock_returnsNotAvailableWithAmounts() {
        when(stockItemRepository.findByIngredientId(1L)).thenReturn(Optional.of(createItem(1L, "Pasta", 500, 500)));

        AvailabilityResponse response = inventoryService.checkAvailability(new AvailabilityRequest(List.of(new OrderItem(1L, 600))));

        assertFalse(response.available());
        assertEquals("Onvoldoende Pasta: nodig 600.0 g, beschikbaar 500.0 g.", response.message());
    }

    @Test
    void createStockItem_newIngredient_savesEmptyItemWithDefaultMinimum() {
        when(stockItemRepository.findByIngredientId(3L)).thenReturn(Optional.empty());

        inventoryService.createStockItem(new IngredientCreatedEvent(3L, "Bloem", "g"));

        ArgumentCaptor<StockItem> captor = ArgumentCaptor.forClass(StockItem.class);
        verify(stockItemRepository).save(captor.capture());
        StockItem saved = captor.getValue();
        assertEquals(3L, saved.getIngredientId());
        assertEquals("Bloem", saved.getIngredientName());
        assertEquals("g", saved.getUnit());
        assertEquals(0, saved.getQuantityAvailable());
        assertEquals(500, saved.getMinimumLevel());
    }

    @Test
    void createStockItem_existingIngredient_neverSavesTwice() {
        when(stockItemRepository.findByIngredientId(3L)).thenReturn(Optional.of(createItem(3L, "Bloem", 0, 500)));

        inventoryService.createStockItem(new IngredientCreatedEvent(3L, "Bloem", "g"));

        verify(stockItemRepository, never()).save(any());
    }

    @Test
    void reserveForOrder_enoughStock_lowersStockAndSavesReservation() {
        StockItem pasta = createItem(1L, "Pasta", 1000, 500);
        when(stockItemRepository.findByIngredientId(1L)).thenReturn(Optional.of(pasta));

        inventoryService.reserveForOrder(confirmedEvent(List.of(new OrderItem(1L, 600))));

        assertEquals(400, pasta.getQuantityAvailable());
        verify(stockItemRepository).save(pasta);
        ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(captor.capture());
        assertEquals(42L, captor.getValue().getOrderId());
        assertEquals(1L, captor.getValue().getIngredientId());
        assertEquals(600, captor.getValue().getQuantity());
    }

    @Test
    void reserveForOrder_tooLittleStock_skipsThatIngredient() {
        StockItem pesto = createItem(2L, "Pesto", 100, 500);
        when(stockItemRepository.findByIngredientId(2L)).thenReturn(Optional.of(pesto));
        when(stockItemRepository.findByIngredientId(9L)).thenReturn(Optional.empty());

        inventoryService.reserveForOrder(confirmedEvent(List.of(new OrderItem(2L, 300), new OrderItem(9L, 1))));

        assertEquals(100, pesto.getQuantityAvailable());
        verify(stockItemRepository, never()).save(any());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void releaseForOrder_givesStockBackAndDeletesReservations() {
        StockItem pasta = createItem(1L, "Pasta", 400, 500);
        Reservation reservation = new Reservation(42L, 1L, 600);
        when(reservationRepository.findByOrderId(42L)).thenReturn(List.of(reservation));
        when(stockItemRepository.findByIngredientId(1L)).thenReturn(Optional.of(pasta));

        inventoryService.releaseForOrder(new OrderCancelledEvent(42L, "klant-1", 7L));

        assertEquals(1000, pasta.getQuantityAvailable());
        verify(stockItemRepository).save(pasta);
        verify(reservationRepository).delete(reservation);
    }

    @Test
    void releaseForOrder_stockItemGone_stillDeletesReservation() {
        Reservation reservation = new Reservation(42L, 1L, 600);
        when(reservationRepository.findByOrderId(42L)).thenReturn(List.of(reservation));
        when(stockItemRepository.findByIngredientId(1L)).thenReturn(Optional.empty());

        inventoryService.releaseForOrder(new OrderCancelledEvent(42L, "klant-1", 7L));

        verify(stockItemRepository, never()).save(any());
        verify(reservationRepository).delete(reservation);
    }

    @Test
    void releaseForOrder_noReservations_changesNothing() {
        when(reservationRepository.findByOrderId(42L)).thenReturn(List.of());

        inventoryService.releaseForOrder(new OrderCancelledEvent(42L, "klant-1", 7L));

        verifyNoInteractions(stockItemRepository);
        verify(reservationRepository, never()).delete(any());
    }
}
