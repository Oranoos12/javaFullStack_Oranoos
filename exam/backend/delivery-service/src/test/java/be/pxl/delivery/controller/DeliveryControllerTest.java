package be.pxl.delivery.controller;

import be.pxl.delivery.dto.request.SlotRequest;
import be.pxl.delivery.dto.response.RunResponse;
import be.pxl.delivery.dto.response.RunStopResponse;
import be.pxl.delivery.dto.response.SlotAvailabilityResponse;
import be.pxl.delivery.dto.response.SlotResponse;
import be.pxl.delivery.exception.ForbiddenException;
import be.pxl.delivery.exception.RunNotFoundException;
import be.pxl.delivery.exception.RunNotStartedException;
import be.pxl.delivery.exception.SlotNotFoundException;
import be.pxl.delivery.exception.StopNotFoundException;
import be.pxl.delivery.model.RunStatus;
import be.pxl.delivery.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeliveryController.class)
class DeliveryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DeliveryService deliveryService;

    private static final String VALID_SLOT_JSON = """
            {
              "date": "2026-12-12",
              "startTime": "12:00:00",
              "endTime": "14:00:00",
              "capacity": 4
            }
            """;

    private static final String NO_DATE_SLOT_JSON = """
            {
              "startTime": "12:00:00",
              "endTime": "14:00:00",
              "capacity": 4
            }
            """;

    private static final String ZERO_CAPACITY_SLOT_JSON = """
            {
              "date": "2026-12-12",
              "startTime": "12:00:00",
              "endTime": "14:00:00",
              "capacity": 0
            }
            """;

    private SlotResponse createSlotResponse() {
        return new SlotResponse(7L, LocalDate.of(2026, 12, 12), LocalTime.of(12, 0), LocalTime.of(14, 0), 4, 1, 3);
    }

    private RunResponse createRunResponse(RunStatus status, boolean delivered) {
        return new RunResponse(3L, 7L, "chauffeur", status, List.of(new RunStopResponse(42L, "Straat 1", delivered)));
    }

    @Test
    void findSlots_returns200() throws Exception {
        when(deliveryService.findSlots()).thenReturn(List.of(createSlotResponse()));

        mockMvc.perform(get("/api/delivery/slots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].date").value("2026-12-12"))
                .andExpect(jsonPath("$[0].freePlaces").value(3));
    }

    @Test
    void createSlot_validRequest_returns201() throws Exception {
        when(deliveryService.createSlot(eq("MEDEWERKER"), any(SlotRequest.class))).thenReturn(createSlotResponse());

        mockMvc.perform(post("/api/delivery/slots")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_SLOT_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.capacity").value(4));

        ArgumentCaptor<SlotRequest> captor = ArgumentCaptor.forClass(SlotRequest.class);
        verify(deliveryService).createSlot(eq("MEDEWERKER"), captor.capture());
        assertEquals(LocalDate.of(2026, 12, 12), captor.getValue().date());
        assertEquals(LocalTime.of(14, 0), captor.getValue().endTime());
    }

    @Test
    void createSlot_noDate_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/delivery/slots")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NO_DATE_SLOT_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("date: Datum is verplicht"));

        verify(deliveryService, never()).createSlot(any(), any());
    }

    @Test
    void createSlot_zeroCapacity_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/delivery/slots")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ZERO_CAPACITY_SLOT_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("capacity: Capaciteit moet groter zijn dan 0"));

        verify(deliveryService, never()).createSlot(any(), any());
    }

    @Test
    void createSlot_notMedewerker_returns403() throws Exception {
        when(deliveryService.createSlot(eq("KLANT"), any(SlotRequest.class)))
                .thenThrow(new ForbiddenException("Enkel de rol MEDEWERKER mag leverslots aanmaken."));

        mockMvc.perform(post("/api/delivery/slots")
                        .header("X-User-Role", "KLANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_SLOT_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void checkSlot_fullSlot_returnsNotAvailable() throws Exception {
        when(deliveryService.checkSlot(7L)).thenReturn(new SlotAvailabilityResponse(7L, false));

        mockMvc.perform(get("/api/delivery/slots/7/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotId").value(7))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void checkSlot_unknownSlot_returns404SlotNotFound() throws Exception {
        when(deliveryService.checkSlot(99L)).thenThrow(new SlotNotFoundException(99L));

        mockMvc.perform(get("/api/delivery/slots/99/availability"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SLOT_NOT_FOUND"));
    }

    @Test
    void checkSlot_idIsNotANumber_returns400() throws Exception {
        mockMvc.perform(get("/api/delivery/slots/abc/availability"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void createSlot_invalidJson_returns400() throws Exception {
        mockMvc.perform(post("/api/delivery/slots")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ geen json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void findMyRuns_returns200() throws Exception {
        when(deliveryService.findMyRuns("CHAUFFEUR", "chauffeur")).thenReturn(List.of(createRunResponse(RunStatus.PLANNED, false)));

        mockMvc.perform(get("/api/delivery/runs/mine")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PLANNED"))
                .andExpect(jsonPath("$[0].stops[0].orderId").value(42));
    }

    @Test
    void startRun_returns200() throws Exception {
        when(deliveryService.startRun("CHAUFFEUR", "chauffeur", 3L)).thenReturn(createRunResponse(RunStatus.IN_PROGRESS, false));

        mockMvc.perform(post("/api/delivery/runs/3/start")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void startRun_unknownRun_returns404() throws Exception {
        when(deliveryService.startRun("CHAUFFEUR", "chauffeur", 99L)).thenThrow(new RunNotFoundException(99L));

        mockMvc.perform(post("/api/delivery/runs/99/start")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Rit met id 99 bestaat niet."));
    }

    @Test
    void markDelivered_returns200() throws Exception {
        when(deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 42L)).thenReturn(createRunResponse(RunStatus.DONE, true));

        mockMvc.perform(post("/api/delivery/runs/3/stops/42/delivered")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.stops[0].delivered").value(true));
    }

    @Test
    void markDelivered_orderNotInRun_returns404() throws Exception {
        when(deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 99L)).thenThrow(new StopNotFoundException(3L, 99L));

        mockMvc.perform(post("/api/delivery/runs/3/stops/99/delivered")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void markDelivered_runNotStarted_returns409() throws Exception {
        when(deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 42L)).thenThrow(new RunNotStartedException(3L));

        mockMvc.perform(post("/api/delivery/runs/3/stops/42/delivered")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RUN_NOT_STARTED"));
    }
}
