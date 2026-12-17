package be.pxl.order.client;

import be.pxl.order.dto.client.AvailabilityRequest;
import be.pxl.order.exception.RecipeNotFoundException;
import be.pxl.order.exception.ServiceUnavailableException;
import be.pxl.order.exception.SlotNotFoundException;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClientFallbackTest {

    private FeignException.NotFound notFound() {
        Request request = Request.create(Request.HttpMethod.GET, "/api/recipes/5", Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.NotFound("404 Not Found", request, null, Map.of());
    }

    @Test
    void recipeFallback_recipeNotFound_throwsRecipeNotFound() {
        RecipeClient fallback = new RecipeClientFallbackFactory().create(notFound());

        RecipeNotFoundException exception = assertThrows(RecipeNotFoundException.class, () -> fallback.findById(5L));

        assertEquals("Recept met id 5 bestaat niet.", exception.getMessage());
    }

    @Test
    void recipeFallback_notFoundWrappedInOtherException_throwsRecipeNotFound() {
        RecipeClient fallback = new RecipeClientFallback(new RuntimeException("circuit breaker", notFound()));

        assertThrows(RecipeNotFoundException.class, () -> fallback.findById(5L));
    }

    @Test
    void recipeFallback_serviceDown_throwsServiceUnavailable() {
        RecipeClient fallback = new RecipeClientFallback(new RuntimeException("Connection refused"));

        ServiceUnavailableException exception = assertThrows(ServiceUnavailableException.class, () -> fallback.findById(5L));

        assertEquals("recipe-service is momenteel niet bereikbaar. Probeer het later opnieuw.", exception.getMessage());
    }

    @Test
    void recipeFallbackFactory_createsRecipeFallback() {
        RecipeClient fallback = new RecipeClientFallbackFactory().create(new RuntimeException("down"));

        assertInstanceOf(RecipeClientFallback.class, fallback);
    }

    @Test
    void inventoryFallback_throwsServiceUnavailable() {
        InventoryClient fallback = new InventoryClientFallback();

        assertThrows(ServiceUnavailableException.class, () -> fallback.checkAvailability(new AvailabilityRequest(List.of())));
    }

    @Test
    void deliveryFallback_throwsServiceUnavailable() {
        DeliveryClient fallback = new DeliveryClientFallback(new RuntimeException("connection refused"));

        assertThrows(ServiceUnavailableException.class, () -> fallback.checkSlot(7L));
    }

    @Test
    void deliveryFallback_slotNotFound_throwsSlotNotFound() {
        DeliveryClient fallback = new DeliveryClientFallbackFactory().create(notFound());

        SlotNotFoundException exception = assertThrows(SlotNotFoundException.class, () -> fallback.checkSlot(99L));

        assertEquals("Leverslot met id 99 bestaat niet.", exception.getMessage());
    }
}
