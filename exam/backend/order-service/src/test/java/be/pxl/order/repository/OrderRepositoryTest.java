package be.pxl.order.repository;

import be.pxl.order.model.Address;
import be.pxl.order.model.Order;
import be.pxl.order.model.OrderLine;
import be.pxl.order.model.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class OrderRepositoryTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private OrderRepository orderRepository;

    @BeforeEach
    void cleanDatabase() {
        orderRepository.deleteAll();
    }

    private Order createOrder(String customerId, LocalDateTime createdAt) {
        Order order = new Order();
        order.setCustomerId(customerId);
        order.setPersons(2);
        order.setSlotId(7L);
        order.setDeliveryAddress(new Address("Elfde-Liniestraat", "24", "3500", "Hasselt"));
        order.setCreatedAt(createdAt);
        order.getLines().add(new OrderLine(1L, "Pasta pesto"));
        order.getLines().add(new OrderLine(2L, "Lasagne"));
        return order;
    }

    @Test
    void savesOrderWithLinesAndAddress() {
        Order saved = orderRepository.save(createOrder("klant-1", LocalDateTime.now()));

        assertNotNull(saved.getId());
        Order found = orderRepository.findById(saved.getId()).orElseThrow();
        assertEquals("klant-1", found.getCustomerId());
        assertEquals(OrderStatus.PLACED, found.getStatus());
        assertEquals("Hasselt", found.getDeliveryAddress().getCity());
        assertEquals(2, found.getLines().size());
    }

    @Test
    void savesStatusAsText() {
        Order order = createOrder("klant-1", LocalDateTime.now());
        order.confirm();

        Order saved = orderRepository.save(order);

        assertEquals(OrderStatus.CONFIRMED, orderRepository.findById(saved.getId()).orElseThrow().getStatus());
    }

    @Test
    void findByCustomerId_returnsOnlyOrdersOfThatCustomerNewestFirst() {
        LocalDateTime now = LocalDateTime.now();
        orderRepository.save(createOrder("klant-1", now.minusDays(2)));
        orderRepository.save(createOrder("klant-1", now));
        orderRepository.save(createOrder("klant-2", now.minusDays(1)));

        List<Order> result = orderRepository.findByCustomerIdOrderByCreatedAtDesc("klant-1");

        assertEquals(2, result.size());
        assertEquals("klant-1", result.get(0).getCustomerId());
        assertTrue(result.get(0).getCreatedAt().isAfter(result.get(1).getCreatedAt()));
    }

    @Test
    void findByCustomerId_unknownCustomer_returnsEmptyList() {
        orderRepository.save(createOrder("klant-1", LocalDateTime.now()));

        assertEquals(0, orderRepository.findByCustomerIdOrderByCreatedAtDesc("klant-9").size());
    }
}
