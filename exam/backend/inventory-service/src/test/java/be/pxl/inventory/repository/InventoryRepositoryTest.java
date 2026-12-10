package be.pxl.inventory.repository;

import be.pxl.inventory.model.Reservation;
import be.pxl.inventory.model.StockItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class InventoryRepositoryTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private StockItemRepository stockItemRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @BeforeEach
    void cleanDatabase() {
        reservationRepository.deleteAll();
        stockItemRepository.deleteAll();
    }

    private StockItem createItem(Long ingredientId, String name) {
        StockItem item = new StockItem();
        item.setIngredientId(ingredientId);
        item.setIngredientName(name);
        item.setUnit("g");
        item.setQuantityAvailable(1000);
        item.setMinimumLevel(500);
        return item;
    }

    @Test
    void findByIngredientId_returnsMatchingItem() {
        stockItemRepository.save(createItem(1L, "Pasta"));
        stockItemRepository.save(createItem(2L, "Pesto"));

        StockItem found = stockItemRepository.findByIngredientId(2L).orElseThrow();

        assertEquals("Pesto", found.getIngredientName());
    }

    @Test
    void findByIngredientId_unknownIngredient_returnsEmpty() {
        stockItemRepository.save(createItem(1L, "Pasta"));

        assertTrue(stockItemRepository.findByIngredientId(9L).isEmpty());
    }

    @Test
    void ingredientIdIsUnique() {
        stockItemRepository.save(createItem(1L, "Pasta"));

        assertThrows(DataIntegrityViolationException.class, () -> stockItemRepository.save(createItem(1L, "Nog eens pasta")));
    }

    @Test
    void findByOrderId_returnsOnlyReservationsOfThatOrder() {
        reservationRepository.save(new Reservation(42L, 1L, 600));
        reservationRepository.save(new Reservation(42L, 2L, 100));
        reservationRepository.save(new Reservation(43L, 1L, 200));

        List<Reservation> result = reservationRepository.findByOrderId(42L);

        assertEquals(2, result.size());
    }
}
