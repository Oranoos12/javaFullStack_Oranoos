package be.pxl.inventory;

import be.pxl.inventory.dto.event.IngredientCreatedEvent;
import be.pxl.inventory.dto.event.OrderCancelledEvent;
import be.pxl.inventory.dto.event.OrderConfirmedEvent;
import be.pxl.inventory.dto.request.OrderItem;
import be.pxl.inventory.repository.ReservationRepository;
import be.pxl.inventory.repository.StockItemRepository;
import be.pxl.inventory.service.InventoryEventListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class InventoryIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryEventListener listener;

    @Autowired
    private StockItemRepository stockItemRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @BeforeEach
    void setUp() throws Exception {
        reservationRepository.deleteAll();
        stockItemRepository.deleteAll();
        listener.onIngredientCreated(new IngredientCreatedEvent(1L, "Pasta", "g"));
        mockMvc.perform(post("/api/inventory/1/replenish")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 1000}"))
                .andExpect(status().isOk());
    }

    private double pastaInStock() {
        return stockItemRepository.findByIngredientId(1L).orElseThrow().getQuantityAvailable();
    }

    @Test
    void newIngredient_startsEmptyAndCanBeReplenished() throws Exception {
        assertEquals(1000, pastaInStock());

        mockMvc.perform(get("/api/inventory").header("X-User-Role", "MEDEWERKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ingredientName").value("Pasta"))
                .andExpect(jsonPath("$[0].minimumLevel").value(500.0));
    }

    @Test
    void checkAvailability_tooMuch_returnsNotAvailable() throws Exception {
        mockMvc.perform(post("/api/inventory/availability")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"ingredientId\": 1, \"quantity\": 1500}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void orderConfirmedThenCancelled_reservesAndGivesStockBack() throws Exception {
        listener.onOrderConfirmed(new OrderConfirmedEvent(42L, "klant-1", 7L, "adres", 2, List.of(new OrderItem(1L, 600))));

        assertEquals(400, pastaInStock());
        assertEquals(1, reservationRepository.findByOrderId(42L).size());
        mockMvc.perform(get("/api/inventory/low-stock").header("X-User-Role", "MEDEWERKER"))
                .andExpect(jsonPath("$.length()").value(1));

        listener.onOrderCancelled(new OrderCancelledEvent(42L, "klant-1", 7L));

        assertEquals(1000, pastaInStock());
        assertEquals(0, reservationRepository.findByOrderId(42L).size());
    }

    @Test
    void ingredientCreatedTwice_makesOnlyOneStockItem() {
        listener.onIngredientCreated(new IngredientCreatedEvent(1L, "Pasta", "g"));

        assertEquals(1, stockItemRepository.count());
    }
}
