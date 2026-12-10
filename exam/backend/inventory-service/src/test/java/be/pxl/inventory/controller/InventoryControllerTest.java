package be.pxl.inventory.controller;

import be.pxl.inventory.dto.request.AvailabilityRequest;
import be.pxl.inventory.dto.request.ReplenishRequest;
import be.pxl.inventory.dto.response.AvailabilityResponse;
import be.pxl.inventory.dto.response.StockItemResponse;
import be.pxl.inventory.exception.ForbiddenException;
import be.pxl.inventory.exception.StockItemNotFoundException;
import be.pxl.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(InventoryController.class)
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    private StockItemResponse createResponse(double available) {
        return new StockItemResponse(101L, 1L, "Pasta", "g", available, 500, available < 500);
    }

    @Test
    void findAll_medewerker_returns200() throws Exception {
        when(inventoryService.findAll("MEDEWERKER")).thenReturn(List.of(createResponse(1000)));

        mockMvc.perform(get("/api/inventory").header("X-User-Role", "MEDEWERKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ingredientName").value("Pasta"))
                .andExpect(jsonPath("$[0].low").value(false));
    }

    @Test
    void findAll_notMedewerker_returns403() throws Exception {
        when(inventoryService.findAll("KLANT")).thenThrow(new ForbiddenException("MEDEWERKER"));

        mockMvc.perform(get("/api/inventory").header("X-User-Role", "KLANT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void findLowStock_returns200() throws Exception {
        when(inventoryService.findLowStock("MEDEWERKER")).thenReturn(List.of(createResponse(100)));

        mockMvc.perform(get("/api/inventory/low-stock").header("X-User-Role", "MEDEWERKER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].low").value(true));
    }

    @Test
    void replenish_validRequest_returns200() throws Exception {
        when(inventoryService.replenish(eq("MEDEWERKER"), eq(1L), any(ReplenishRequest.class))).thenReturn(createResponse(1500));

        mockMvc.perform(post("/api/inventory/1/replenish")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantityAvailable").value(1500.0));

        ArgumentCaptor<ReplenishRequest> captor = ArgumentCaptor.forClass(ReplenishRequest.class);
        verify(inventoryService).replenish(eq("MEDEWERKER"), eq(1L), captor.capture());
        assertEquals(500, captor.getValue().quantity());
    }

    @Test
    void replenish_negativeQuantity_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/inventory/1/replenish")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("quantity: Hoeveelheid moet groter zijn dan 0"));

        verify(inventoryService, never()).replenish(any(), any(), any());
    }

    @Test
    void replenish_unknownIngredient_returns404() throws Exception {
        when(inventoryService.replenish(eq("MEDEWERKER"), eq(99L), any(ReplenishRequest.class)))
                .thenThrow(new StockItemNotFoundException(99L));

        mockMvc.perform(post("/api/inventory/99/replenish")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 500}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Er is geen voorraad voor ingrediënt 99."));
    }

    @Test
    void checkAvailability_returns200WithResult() throws Exception {
        when(inventoryService.checkAvailability(any(AvailabilityRequest.class)))
                .thenReturn(new AvailabilityResponse(false, "Onvoldoende Pasta"));

        mockMvc.perform(post("/api/inventory/availability")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"ingredientId\": 1, \"quantity\": 600}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").value("Onvoldoende Pasta"));

        ArgumentCaptor<AvailabilityRequest> captor = ArgumentCaptor.forClass(AvailabilityRequest.class);
        verify(inventoryService).checkAvailability(captor.capture());
        assertEquals(1L, captor.getValue().items().get(0).ingredientId());
        assertEquals(600, captor.getValue().items().get(0).quantity());
    }
}
