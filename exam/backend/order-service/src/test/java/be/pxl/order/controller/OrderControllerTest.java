package be.pxl.order.controller;

import be.pxl.order.dto.request.AddressDto;
import be.pxl.order.dto.request.OrderRequest;
import be.pxl.order.dto.response.OrderLineResponse;
import be.pxl.order.dto.response.OrderResponse;
import be.pxl.order.exception.ForbiddenException;
import be.pxl.order.exception.InsufficientStockException;
import be.pxl.order.exception.OrderNotCancellableException;
import be.pxl.order.exception.OrderNotFoundException;
import be.pxl.order.exception.RecipeNotFoundException;
import be.pxl.order.exception.ServiceUnavailableException;
import be.pxl.order.exception.SlotFullException;
import be.pxl.order.exception.SlotNotFoundException;
import be.pxl.order.model.OrderStatus;
import be.pxl.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    private static final String VALID_JSON = """
            {
              "persons": 2,
              "slotId": 7,
              "address": {
                "street": "Elfde-Liniestraat",
                "number": "24",
                "postalCode": "3500",
                "city": "Hasselt"
              },
              "recipeIds": [1, 2]
            }
            """;

    private static final String ZERO_PERSONS_JSON = """
            {
              "persons": 0,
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

    private static final String NO_RECIPES_JSON = """
            {
              "persons": 2,
              "slotId": 7,
              "address": {
                "street": "Elfde-Liniestraat",
                "number": "24",
                "postalCode": "3500",
                "city": "Hasselt"
              },
              "recipeIds": []
            }
            """;

    private static final String BLANK_CITY_JSON = """
            {
              "persons": 2,
              "slotId": 7,
              "address": {
                "street": "Elfde-Liniestraat",
                "number": "24",
                "postalCode": "3500",
                "city": ""
              },
              "recipeIds": [1]
            }
            """;

    private OrderResponse createResponse(Long id, OrderStatus status) {
        AddressDto address = new AddressDto("Elfde-Liniestraat", "24", "3500", "Hasselt");
        return new OrderResponse(id, "klant-1", 2, 7L, address, status, LocalDateTime.now(),
                List.of(new OrderLineResponse(1L, "Pasta pesto")));
    }

    @Test
    void placeOrder_validRequest_returns201() throws Exception {
        when(orderService.placeOrder(eq("KLANT"), eq("klant-1"), any(OrderRequest.class)))
                .thenReturn(createResponse(42L, OrderStatus.CONFIRMED));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.address.city").value("Hasselt"))
                .andExpect(jsonPath("$.lines[0].recipeName").value("Pasta pesto"));
    }

    @Test
    void placeOrder_zeroPersons_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ZERO_PERSONS_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("persons: Aantal personen moet groter zijn dan 0"));

        verify(orderService, never()).placeOrder(any(), any(), any());
    }

    @Test
    void placeOrder_noRecipes_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NO_RECIPES_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("recipeIds: Kies minstens één recept"));

        verify(orderService, never()).placeOrder(any(), any(), any());
    }

    @Test
    void placeOrder_blankCity_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BLANK_CITY_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("address.city: Gemeente is verplicht"));

        verify(orderService, never()).placeOrder(any(), any(), any());
    }

    @Test
    void placeOrder_notKlant_returns403() throws Exception {
        when(orderService.placeOrder(eq("CHAUFFEUR"), eq("chauffeur-1"), any(OrderRequest.class)))
                .thenThrow(new ForbiddenException("Enkel een ingelogde KLANT mag bestellingen beheren."));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "CHAUFFEUR")
                        .header("X-User-Id", "chauffeur-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void placeOrder_unknownSlot_returns404SlotNotFound() throws Exception {
        when(orderService.placeOrder(any(), any(), any(OrderRequest.class))).thenThrow(new SlotNotFoundException(99L));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SLOT_NOT_FOUND"));
    }

    @Test
    void placeOrder_invalidJson_returns400() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"persons\": \"veel\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void placeOrder_slotFull_returns409SlotFull() throws Exception {
        when(orderService.placeOrder(any(), any(), any(OrderRequest.class))).thenThrow(new SlotFullException(7L));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_FULL"))
                .andExpect(jsonPath("$.message").value("Leverslot 7 is volzet of de rit is al vertrokken."));
    }

    @Test
    void placeOrder_notEnoughStock_returns409InsufficientStock() throws Exception {
        when(orderService.placeOrder(any(), any(), any(OrderRequest.class)))
                .thenThrow(new InsufficientStockException("Niet genoeg Pasta"));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test
    void placeOrder_unknownRecipe_returns404RecipeNotFound() throws Exception {
        when(orderService.placeOrder(any(), any(), any(OrderRequest.class))).thenThrow(new RecipeNotFoundException(1L));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPE_NOT_FOUND"));
    }

    @Test
    void placeOrder_serviceDown_returns503() throws Exception {
        when(orderService.placeOrder(any(), any(), any(OrderRequest.class)))
                .thenThrow(new ServiceUnavailableException("inventory-service"));

        mockMvc.perform(post("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void findMyOrders_returns200() throws Exception {
        when(orderService.findMyOrders("KLANT", "klant-1")).thenReturn(List.of(createResponse(1L, OrderStatus.CONFIRMED)));

        mockMvc.perform(get("/api/orders")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].customerId").value("klant-1"));
    }

    @Test
    void findById_existingOrder_returns200() throws Exception {
        when(orderService.findById("KLANT", "klant-1", 5L)).thenReturn(createResponse(5L, OrderStatus.CONFIRMED));

        mockMvc.perform(get("/api/orders/5")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void findById_unknownOrder_returns404() throws Exception {
        when(orderService.findById("KLANT", "klant-1", 99L)).thenThrow(new OrderNotFoundException(99L));

        mockMvc.perform(get("/api/orders/99")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void cancel_confirmedOrder_returns200() throws Exception {
        when(orderService.cancel("KLANT", "klant-1", 5L)).thenReturn(createResponse(5L, OrderStatus.CANCELLED));

        mockMvc.perform(post("/api/orders/5/cancel")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        verify(orderService).cancel("KLANT", "klant-1", 5L);
    }

    @Test
    void cancel_deliveredOrder_returns409NotCancellable() throws Exception {
        when(orderService.cancel("KLANT", "klant-1", 5L))
                .thenThrow(new OrderNotCancellableException(5L, OrderStatus.DELIVERED));

        mockMvc.perform(post("/api/orders/5/cancel")
                        .header("X-User-Role", "KLANT")
                        .header("X-User-Id", "klant-1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_CANCELLABLE"));
    }
}
