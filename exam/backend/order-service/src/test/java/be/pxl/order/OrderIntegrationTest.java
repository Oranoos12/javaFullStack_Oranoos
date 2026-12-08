package be.pxl.order;

import be.pxl.order.client.DeliveryClient;
import be.pxl.order.client.InventoryClient;
import be.pxl.order.client.RecipeClient;
import be.pxl.order.dto.client.AvailabilityRequest;
import be.pxl.order.dto.client.AvailabilityResponse;
import be.pxl.order.dto.client.RecipeDto;
import be.pxl.order.dto.client.RecipeIngredientDto;
import be.pxl.order.dto.client.SlotAvailabilityResponse;
import be.pxl.order.dto.event.OrderCancelledEvent;
import be.pxl.order.dto.event.OrderConfirmedEvent;
import be.pxl.order.model.Order;
import be.pxl.order.model.OrderStatus;
import be.pxl.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class OrderIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderRepository orderRepository;

    @MockitoBean
    private RecipeClient recipeClient;

    @MockitoBean
    private InventoryClient inventoryClient;

    @MockitoBean
    private DeliveryClient deliveryClient;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private static final String ORDER_JSON = """
            {
              "persons": 2,
              "slotId": 7,
              "address": {
                "street": "Elfde-Liniestraat",
                "number": "24",
                "postalCode": "3500",
                "city": "Hasselt"
              },
              "recipeIds": [1]
            }
            """;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        when(recipeClient.findById(1L)).thenReturn(new RecipeDto(1L, "Pasta pesto",
                List.of(new RecipeIngredientDto(10L, "Pasta", "g", 100))));
        when(inventoryClient.checkAvailability(any(AvailabilityRequest.class))).thenReturn(new AvailabilityResponse(true, "OK"));
    }

    @Test
    void placeOrder_savesConfirmedOrderInDatabaseAndPublishesEvent() throws Exception {
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.lines[0].recipeName").value("Pasta pesto"));

        List<Order> orders = orderRepository.findByCustomerIdOrderByCreatedAtDesc("klant-1");
        assertEquals(1, orders.size());
        assertEquals(OrderStatus.CONFIRMED, orders.get(0).getStatus());
        assertEquals(1, orders.get(0).getLines().size());
        verify(rabbitTemplate).convertAndSend(eq("order.confirmed"), eq(""), any(OrderConfirmedEvent.class));
    }

    @Test
    void placeOrder_slotFull_returns409AndSavesNothing() throws Exception {
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, false));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_FULL"));

        assertEquals(0, orderRepository.count());
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void cancel_placedOrder_changesStatusInDatabase() throws Exception {
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER_JSON))
                .andExpect(status().isCreated());
        Long id = orderRepository.findByCustomerIdOrderByCreatedAtDesc("klant-1").get(0).getId();

        mockMvc.perform(post("/api/orders/" + id + "/cancel")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(OrderStatus.CANCELLED, orderRepository.findById(id).orElseThrow().getStatus());
        verify(rabbitTemplate).convertAndSend(eq("order.cancelled"), eq(""), any(OrderCancelledEvent.class));
    }

    @Test
    void findById_orderOfOtherCustomer_returns403() throws Exception {
        when(deliveryClient.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, true));
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER_JSON))
                .andExpect(status().isCreated());
        Long id = orderRepository.findByCustomerIdOrderByCreatedAtDesc("klant-1").get(0).getId();

        mockMvc.perform(get("/api/orders/" + id)
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
