package be.pxl.delivery;

import be.pxl.delivery.dto.event.DeliveryStartedEvent;
import be.pxl.delivery.dto.event.OrderCancelledEvent;
import be.pxl.delivery.dto.event.OrderConfirmedEvent;
import be.pxl.delivery.dto.event.OrderDeliveredEvent;
import be.pxl.delivery.model.DeliveryRun;
import be.pxl.delivery.model.DeliverySlot;
import be.pxl.delivery.model.RunStatus;
import be.pxl.delivery.repository.DeliveryRunRepository;
import be.pxl.delivery.repository.DeliverySlotRepository;
import be.pxl.delivery.service.OrderEventListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class DeliveryIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderEventListener listener;

    @Autowired
    private DeliverySlotRepository slotRepository;

    @Autowired
    private DeliveryRunRepository runRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private Long slotId;

    @BeforeEach
    void setUp() {
        runRepository.deleteAll();
        slotRepository.deleteAll();
        DeliverySlot slot = slotRepository.save(new DeliverySlot(LocalDate.of(2026, 12, 10), LocalTime.of(19, 0), LocalTime.of(21, 0), 2));
        slotId = slot.getId();
    }

    private void confirmOrder(Long orderId) {
        listener.onOrderConfirmed(new OrderConfirmedEvent(orderId, "klant-1", slotId, "Straat " + orderId, 2));
    }

    @Test
    void slotFull_afterTwoOrders_isNoLongerAvailable() throws Exception {
        mockMvc.perform(get("/api/delivery/slots/" + slotId + "/availability"))
                .andExpect(jsonPath("$.available").value(true));

        confirmOrder(1L);
        confirmOrder(2L);

        mockMvc.perform(get("/api/delivery/slots/" + slotId + "/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
        assertEquals(2, slotRepository.findById(slotId).orElseThrow().getBooked());
        assertEquals(1, runRepository.count());
        assertEquals(2, runRepository.findBySlotId(slotId).orElseThrow().getStops().size());
    }

    @Test
    void cancelOrder_freesPlaceInSlotAgain() throws Exception {
        confirmOrder(1L);
        confirmOrder(2L);

        listener.onOrderCancelled(new OrderCancelledEvent(1L, "klant-1", slotId));

        mockMvc.perform(get("/api/delivery/slots/" + slotId + "/availability"))
                .andExpect(jsonPath("$.available").value(true));
        DeliveryRun run = runRepository.findBySlotId(slotId).orElseThrow();
        assertEquals(1, run.getStops().size());
        assertEquals(2L, run.getStops().get(0).getOrderId());
    }

    @Test
    void driver_startsRunAndDeliversAllOrders() throws Exception {
        confirmOrder(1L);
        confirmOrder(2L);
        Long runId = runRepository.findBySlotId(slotId).orElseThrow().getId();

        mockMvc.perform(get("/api/delivery/runs/mine")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stops.length()").value(2));

        mockMvc.perform(post("/api/delivery/runs/" + runId + "/start")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        verify(rabbitTemplate).convertAndSend(eq("delivery.started"), eq(""), any(DeliveryStartedEvent.class));

        mockMvc.perform(post("/api/delivery/runs/" + runId + "/stops/1/delivered")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/delivery/runs/" + runId + "/stops/2/delivered")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        assertEquals(RunStatus.DONE, runRepository.findById(runId).orElseThrow().getStatus());
        verify(rabbitTemplate).convertAndSend(eq("delivery.completed"), eq(""), eq(new OrderDeliveredEvent(2L)));
    }

    @Test
    void otherDriver_cannotStartRun() throws Exception {
        confirmOrder(1L);
        Long runId = runRepository.findBySlotId(slotId).orElseThrow().getId();

        mockMvc.perform(post("/api/delivery/runs/" + runId + "/start")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "andere-chauffeur"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
