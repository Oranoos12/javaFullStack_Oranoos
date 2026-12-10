package be.pxl.delivery.repository;

import be.pxl.delivery.model.DeliveryRun;
import be.pxl.delivery.model.DeliverySlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class DeliveryRepositoryTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private DeliverySlotRepository slotRepository;

    @Autowired
    private DeliveryRunRepository runRepository;

    @BeforeEach
    void cleanDatabase() {
        runRepository.deleteAll();
        slotRepository.deleteAll();
    }

    @Test
    void findAllOrdered_sortsOnDateThenStartTime() {
        slotRepository.save(new DeliverySlot(LocalDate.of(2026, 12, 11), LocalTime.of(12, 0), LocalTime.of(14, 0), 5));
        slotRepository.save(new DeliverySlot(LocalDate.of(2026, 12, 10), LocalTime.of(19, 0), LocalTime.of(21, 0), 2));
        slotRepository.save(new DeliverySlot(LocalDate.of(2026, 12, 10), LocalTime.of(17, 0), LocalTime.of(19, 0), 5));

        List<DeliverySlot> result = slotRepository.findAllByOrderByDateAscStartTimeAsc();

        assertEquals(3, result.size());
        assertEquals(LocalTime.of(17, 0), result.get(0).getStartTime());
        assertEquals(LocalTime.of(19, 0), result.get(1).getStartTime());
        assertEquals(LocalDate.of(2026, 12, 11), result.get(2).getDate());
    }

    @Test
    void savesRunWithStops() {
        DeliveryRun run = new DeliveryRun(7L, "chauffeur");
        run.addStop(1L, "Straat 1");
        run.addStop(2L, "Straat 2");

        DeliveryRun saved = runRepository.save(run);

        DeliveryRun found = runRepository.findById(saved.getId()).orElseThrow();
        assertEquals(2, found.getStops().size());
        assertEquals("Straat 2", found.findStop(2L).getAddress());
    }

    @Test
    void findBySlotId_returnsRunOfThatSlot() {
        runRepository.save(new DeliveryRun(7L, "chauffeur"));
        runRepository.save(new DeliveryRun(8L, "chauffeur"));

        assertEquals(7L, runRepository.findBySlotId(7L).orElseThrow().getSlotId());
        assertTrue(runRepository.findBySlotId(99L).isEmpty());
    }

    @Test
    void findByDriverId_returnsOnlyRunsOfThatDriver() {
        runRepository.save(new DeliveryRun(7L, "chauffeur"));
        runRepository.save(new DeliveryRun(8L, "chauffeur"));
        runRepository.save(new DeliveryRun(9L, "andere"));

        assertEquals(2, runRepository.findByDriverId("chauffeur").size());
    }
}
