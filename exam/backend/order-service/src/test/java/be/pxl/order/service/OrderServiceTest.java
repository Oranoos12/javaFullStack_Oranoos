package be.pxl.order.service;

import be.pxl.order.client.DeliveryClient;
import be.pxl.order.client.InventoryClient;
import be.pxl.order.client.RecipeClient;
import be.pxl.order.dto.client.AvailabilityRequest;
import be.pxl.order.dto.client.AvailabilityResponse;
import be.pxl.order.dto.client.OrderItem;
import be.pxl.order.dto.client.RecipeDto;
import be.pxl.order.dto.client.RecipeIngredientDto;
import be.pxl.order.dto.client.SlotAvailabilityResponse;
import be.pxl.order.dto.event.OrderCancelledEvent;
import be.pxl.order.dto.event.OrderConfirmedEvent;
import be.pxl.order.dto.request.AddressDto;
import be.pxl.order.dto.request.OrderRequest;
import be.pxl.order.dto.response.OrderResponse;
import be.pxl.order.exception.ForbiddenException;
import be.pxl.order.exception.InsufficientStockException;
import be.pxl.order.exception.OrderNotCancellableException;
import be.pxl.order.exception.OrderNotFoundException;
import be.pxl.order.exception.RecipeNotFoundException;
import be.pxl.order.exception.SlotFullException;
import be.pxl.order.model.Address;
import be.pxl.order.model.Order;
import be.pxl.order.model.OrderLine;
import be.pxl.order.model.OrderStatus;
import be.pxl.order.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final String KLANT = "KLANT";
    private static final String CUSTOMER_ID = "klant-1";

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RecipeClient recipeClient;

    @Mock
    private InventoryClient inventoryClient;

    @Mock
    private DeliveryClient deliveryClient;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private OrderService orderService;

    private OrderRequest createRequest() {
        AddressDto address = new AddressDto("Elfde-Liniestraat", "24", "3500", "Hasselt");
        return new OrderRequest(2, 7L, address, List.of(1L, 2L));
    }

    private void mockRecipes() {
        when(recipeClient.findById(1L)).thenReturn(new RecipeDto(1L, "Pasta pesto", List.of(
                new RecipeIngredientDto(10L, "Pasta", "g", 100),
                new RecipeIngredientDto(11L, "Pesto", "g", 50))));
        when(recipeClient.findById(2L)).thenReturn(new RecipeDto(2L, "Lasagne", List.of(
                new RecipeIngredientDto(10L, "Pasta", "g", 200))));
    }

    private void mockSaveWithId(Long id) {
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(id);
            return order;
        });
    }

    private Order createOrder(Long id, String customerId, OrderStatus status) {
        Order order = new Order();
        order.setId(id);
        order.setCustomerId(customerId);
        order.setPersons(2);
        order.setSlotId(7L);
        order.setDeliveryAddress(new Address("Elfde-Liniestraat", "24", "3500", "Hasselt"));
        order.setStatus(status);
        order.getLines().add(new OrderLine(1L, "Pasta pesto"));
        return order;
    }

    @Test
    void placeOrder_everythingAvailable_savesConfirmedOrder() {
        mockRecipes();
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class))).thenReturn(new AvailabilityResponse(true, "OK"));
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));
        mockSaveWithId(42L);

        OrderResponse response = orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest());

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        Order saved = captor.getValue();
        assertEquals(CUSTOMER_ID, saved.getCustomerId());
        assertEquals(2, saved.getPersons());
        assertEquals(7L, saved.getSlotId());
        assertEquals("Hasselt", saved.getDeliveryAddress().getCity());
        assertEquals(OrderStatus.CONFIRMED, saved.getStatus());
        assertEquals(2, saved.getLines().size());
        assertEquals("Lasagne", saved.getLines().get(1).getRecipeName());

        assertEquals(42L, response.id());
        assertEquals(OrderStatus.CONFIRMED, response.status());
        assertEquals("3500", response.address().postalCode());
        assertEquals(2, response.lines().size());
    }

    @Test
    void placeOrder_addsUpIngredientsOfAllRecipesTimesPersons() {
        mockRecipes();
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class))).thenReturn(new AvailabilityResponse(true, "OK"));
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));
        mockSaveWithId(42L);

        orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest());

        ArgumentCaptor<AvailabilityRequest> captor = ArgumentCaptor.forClass(AvailabilityRequest.class);
        verify(inventoryClient).checkAvailability(captor.capture());
        List<OrderItem> items = captor.getValue().items();
        assertEquals(2, items.size());
        assertEquals(new OrderItem(10L, 600.0), items.get(0));
        assertEquals(new OrderItem(11L, 100.0), items.get(1));
    }

    @Test
    void placeOrder_publishesOrderConfirmedEvent() {
        mockRecipes();
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class))).thenReturn(new AvailabilityResponse(true, "OK"));
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));
        mockSaveWithId(42L);

        orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest());

        ArgumentCaptor<OrderConfirmedEvent> captor = ArgumentCaptor.forClass(OrderConfirmedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("order.confirmed"), eq(""), captor.capture());
        OrderConfirmedEvent event = captor.getValue();
        assertEquals(42L, event.orderId());
        assertEquals(CUSTOMER_ID, event.customerId());
        assertEquals(7L, event.slotId());
        assertEquals("Elfde-Liniestraat 24, 3500 Hasselt", event.address());
        assertEquals(2, event.persons());
        assertEquals(2, event.items().size());
    }

    @Test
    void placeOrder_notEnoughStock_throwsAndNeverSaves() {
        mockRecipes();
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class)))
                .thenReturn(new AvailabilityResponse(false, "Niet genoeg Pasta"));

        InsufficientStockException exception = assertThrows(InsufficientStockException.class,
                () -> orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest()));

        assertEquals("Niet genoeg Pasta", exception.getMessage());
        verify(deliveryClient, never()).checkSlot(any());
        verify(orderRepository, never()).save(any());
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void placeOrder_slotFull_throwsAndNeverSaves() {
        mockRecipes();
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class))).thenReturn(new AvailabilityResponse(true, "OK"));
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, false));

        assertThrows(SlotFullException.class, () -> orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest()));

        verify(orderRepository, never()).save(any());
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void placeOrder_unknownRecipe_throwsAndNeverChecksStock() {
        when(recipeClient.findById(1L)).thenThrow(new RecipeNotFoundException(1L));

        assertThrows(RecipeNotFoundException.class, () -> orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest()));

        verifyNoInteractions(inventoryClient, deliveryClient, orderRepository);
    }

    @Test
    void placeOrder_brokerDown_stillSavesOrder() {
        mockRecipes();
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class))).thenReturn(new AvailabilityResponse(true, "OK"));
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));
        mockSaveWithId(42L);
        doThrow(new AmqpException("broker down")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(Object.class));

        OrderResponse response = orderService.placeOrder(KLANT, CUSTOMER_ID, createRequest());

        assertEquals(42L, response.id());
        verify(orderRepository).save(any(Order.class));
    }

    @Test
    void placeOrder_wrongRole_throwsForbiddenAndCallsNothing() {
        assertThrows(ForbiddenException.class, () -> orderService.placeOrder("CHAUFFEUR", CUSTOMER_ID, createRequest()));

        verifyNoInteractions(recipeClient, inventoryClient, deliveryClient, orderRepository, rabbitTemplate);
    }

    @Test
    void placeOrder_noCustomerId_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> orderService.placeOrder(KLANT, " ", createRequest()));

        verifyNoInteractions(recipeClient, orderRepository);
    }

    @Test
    void placeOrder_noRole_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> orderService.placeOrder(null, CUSTOMER_ID, createRequest()));

        verifyNoInteractions(recipeClient, orderRepository);
    }

    @Test
    void findMyOrders_returnsOrdersOfCustomer() {
        when(orderRepository.findByCustomerIdOrderByCreatedAtDesc(CUSTOMER_ID)).thenReturn(List.of(
                createOrder(2L, CUSTOMER_ID, OrderStatus.CONFIRMED),
                createOrder(1L, CUSTOMER_ID, OrderStatus.DELIVERED)));

        List<OrderResponse> result = orderService.findMyOrders(KLANT, CUSTOMER_ID);

        assertEquals(2, result.size());
        assertEquals(2L, result.get(0).id());
        assertEquals(OrderStatus.DELIVERED, result.get(1).status());
    }

    @Test
    void findMyOrders_wrongRole_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> orderService.findMyOrders("ADMIN", CUSTOMER_ID));

        verifyNoInteractions(orderRepository);
    }

    @Test
    void findById_ownOrder_returnsResponse() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, CUSTOMER_ID, OrderStatus.CONFIRMED)));

        OrderResponse response = orderService.findById(KLANT, CUSTOMER_ID, 5L);

        assertEquals(5L, response.id());
        assertEquals("Elfde-Liniestraat", response.address().street());
        assertEquals("Pasta pesto", response.lines().get(0).recipeName());
    }

    @Test
    void findById_orderOfOtherCustomer_throwsForbidden() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, "klant-2", OrderStatus.CONFIRMED)));

        assertThrows(ForbiddenException.class, () -> orderService.findById(KLANT, CUSTOMER_ID, 5L));
    }

    @Test
    void findById_unknownOrder_throwsNotFound() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.findById(KLANT, CUSTOMER_ID, 99L));
    }

    @Test
    void cancel_confirmedOrder_savesCancelledOrder() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, CUSTOMER_ID, OrderStatus.CONFIRMED)));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.cancel(KLANT, CUSTOMER_ID, 5L);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        assertEquals(OrderStatus.CANCELLED, captor.getValue().getStatus());
        assertEquals(OrderStatus.CANCELLED, response.status());
    }

    @Test
    void cancel_confirmedOrder_publishesOrderCancelledEvent() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, CUSTOMER_ID, OrderStatus.CONFIRMED)));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.cancel(KLANT, CUSTOMER_ID, 5L);

        ArgumentCaptor<OrderCancelledEvent> captor = ArgumentCaptor.forClass(OrderCancelledEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("order.cancelled"), eq(""), captor.capture());
        assertEquals(new OrderCancelledEvent(5L, CUSTOMER_ID, 7L), captor.getValue());
    }

    @Test
    void cancel_deliveredOrder_throwsAndNeverSaves() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, CUSTOMER_ID, OrderStatus.DELIVERED)));

        assertThrows(OrderNotCancellableException.class, () -> orderService.cancel(KLANT, CUSTOMER_ID, 5L));

        verify(orderRepository, never()).save(any());
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void cancel_orderOfOtherCustomer_throwsForbiddenAndNeverSaves() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, "klant-2", OrderStatus.CONFIRMED)));

        assertThrows(ForbiddenException.class, () -> orderService.cancel(KLANT, CUSTOMER_ID, 5L));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void markInDelivery_setsAllOrdersInDelivery() {
        Order first = createOrder(1L, CUSTOMER_ID, OrderStatus.CONFIRMED);
        Order second = createOrder(2L, "klant-2", OrderStatus.CONFIRMED);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(first));
        when(orderRepository.findById(2L)).thenReturn(Optional.of(second));

        orderService.markInDelivery(List.of(1L, 2L));

        verify(orderRepository, times(2)).save(any(Order.class));
        assertEquals(OrderStatus.IN_DELIVERY, first.getStatus());
        assertEquals(OrderStatus.IN_DELIVERY, second.getStatus());
    }

    @Test
    void markInDelivery_unknownOrder_throwsNotFound() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.markInDelivery(List.of(99L)));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void markDelivered_orderInDelivery_savesDeliveredOrder() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(createOrder(5L, CUSTOMER_ID, OrderStatus.IN_DELIVERY)));

        orderService.markDelivered(5L);

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        assertEquals(OrderStatus.DELIVERED, captor.getValue().getStatus());
    }

    @Test
    void markDelivered_unknownOrder_throwsNotFound() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.markDelivered(99L));

        verify(orderRepository, never()).save(any());
    }
}
