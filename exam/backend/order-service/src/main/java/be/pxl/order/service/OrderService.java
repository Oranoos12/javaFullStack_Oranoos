package be.pxl.order.service;

import be.pxl.order.client.DeliveryClient;
import be.pxl.order.client.InventoryClient;
import be.pxl.order.client.RecipeClient;
import be.pxl.order.dto.client.*;
import be.pxl.order.dto.event.OrderCancelledEvent;
import be.pxl.order.dto.event.OrderConfirmedEvent;
import be.pxl.order.dto.request.AddressDto;
import be.pxl.order.dto.response.OrderLineResponse;
import be.pxl.order.dto.request.OrderRequest;
import be.pxl.order.dto.response.OrderResponse;
import be.pxl.order.exception.ForbiddenException;
import be.pxl.order.exception.InsufficientStockException;
import be.pxl.order.exception.OrderNotFoundException;
import be.pxl.order.exception.SlotFullException;
import be.pxl.order.model.Address;
import be.pxl.order.model.Order;
import be.pxl.order.model.OrderLine;
import be.pxl.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final RecipeClient recipeClient;
    private final InventoryClient inventoryClient;
    private final DeliveryClient deliveryClient;
    private final RabbitTemplate rabbitTemplate;

    public OrderService(OrderRepository orderRepository,
                        RecipeClient recipeClient,
                        InventoryClient inventoryClient,
                        DeliveryClient deliveryClient,
                        RabbitTemplate rabbitTemplate) {
        this.orderRepository = orderRepository;
        this.recipeClient = recipeClient;
        this.inventoryClient = inventoryClient;
        this.deliveryClient = deliveryClient;
        this.rabbitTemplate = rabbitTemplate;
    }

    public OrderResponse placeOrder(String role, String customerId, OrderRequest request) {
        checkKlant(role, customerId);
        log.info("Nieuwe bestelling van klant {} voor {} personen", customerId, request.persons());

        Order order = new Order();
        order.setCustomerId(customerId);
        order.setPersons(request.persons());
        order.setSlotId(request.slotId());
        order.setDeliveryAddress(toAddress(request.address()));

        Map<Long, Double> totals = new LinkedHashMap<>();
        for (Long recipeId : request.recipeIds()) {
            RecipeDto recipe = recipeClient.findById(recipeId);
            order.getLines().add(new OrderLine(recipe.id(), recipe.name()));
            for (RecipeIngredientDto ingredient : recipe.ingredients()) {
                double needed = ingredient.quantityPerPerson() * request.persons();
                double current = totals.getOrDefault(ingredient.ingredientId(), 0.0);
                totals.put(ingredient.ingredientId(), current + needed);
            }
        }

        List<OrderItem> items = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : totals.entrySet()) {
            items.add(new OrderItem(entry.getKey(), entry.getValue()));
        }

        AvailabilityResponse stock = inventoryClient.checkAvailability(new AvailabilityRequest(items));
        if (!stock.available()) {
            throw new InsufficientStockException(stock.message());
        }

        SlotAvailabilityResponse slot = deliveryClient.checkSlot(request.slotId());
        if (!slot.available()) {
            throw new SlotFullException(request.slotId());
        }

        order.confirm();
        Order saved = orderRepository.save(order);
        log.info("Bestelling {} bevestigd", saved.getId());

        publish("order.confirmed", new OrderConfirmedEvent(
                saved.getId(),
                saved.getCustomerId(),
                saved.getSlotId(),
                saved.getDeliveryAddress().toText(),
                saved.getPersons(),
                items));

        return toResponse(saved);
    }

    public List<OrderResponse> findMyOrders(String role, String customerId) {
        checkKlant(role, customerId);
        List<OrderResponse> result = new ArrayList<>();
        for (Order order : orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)) {
            result.add(toResponse(order));
        }
        return result;
    }

    public OrderResponse findById(String role, String customerId, Long id) {
        checkKlant(role, customerId);
        return toResponse(getOwnOrder(customerId, id));
    }

    public OrderResponse cancel(String role, String customerId, Long id) {
        checkKlant(role, customerId);
        Order order = getOwnOrder(customerId, id);
        order.cancel();
        Order saved = orderRepository.save(order);
        log.info("Bestelling {} geannuleerd", saved.getId());

        publish("order.cancelled", new OrderCancelledEvent(saved.getId(), saved.getCustomerId(), saved.getSlotId()));
        return toResponse(saved);
    }

    public void markInDelivery(List<Long> orderIds) {
        for (Long orderId : orderIds) {
            Order order = getOrder(orderId);
            order.markInDelivery();
            orderRepository.save(order);
            log.info("Bestelling {} is onderweg", orderId);
        }
    }

    public void markDelivered(Long orderId) {
        Order order = getOrder(orderId);
        order.markDelivered();
        orderRepository.save(order);
        log.info("Bestelling {} is geleverd", orderId);
    }

    private void checkKlant(String role, String customerId) {
        if (!"KLANT".equals(role) || customerId == null || customerId.isBlank()) {
            throw new ForbiddenException("Enkel een ingelogde KLANT mag bestellingen beheren.");
        }
    }

    private Order getOrder(Long id) {
        return orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    private Order getOwnOrder(String customerId, Long id) {
        Order order = getOrder(id);
        if (!order.getCustomerId().equals(customerId)) {
            throw new ForbiddenException("Deze bestelling hoort niet bij jou.");
        }
        return order;
    }

    private void publish(String exchange, Object event) {
        try {
            rabbitTemplate.convertAndSend(exchange, "", event);
        } catch (AmqpException e) {
            log.warn("Broker onbereikbaar, event {} niet verstuurd", exchange);
        }
    }

    private Address toAddress(AddressDto dto) {
        return new Address(dto.street(), dto.number(), dto.postalCode(), dto.city());
    }

    private OrderResponse toResponse(Order order) {
        List<OrderLineResponse> lines = new ArrayList<>();
        for (OrderLine line : order.getLines()) {
            lines.add(new OrderLineResponse(line.getRecipeId(), line.getRecipeName()));
        }

        Address address = order.getDeliveryAddress();
        AddressDto addressDto = new AddressDto(address.getStreet(), address.getNumber(), address.getPostalCode(), address.getCity());

        return new OrderResponse(
                order.getId(),
                order.getCustomerId(),
                order.getPersons(),
                order.getSlotId(),
                addressDto,
                order.getStatus(),
                order.getCreatedAt(),
                lines);
    }
}