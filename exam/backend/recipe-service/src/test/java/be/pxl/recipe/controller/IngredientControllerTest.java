package be.pxl.recipe.controller;

import be.pxl.recipe.dto.request.IngredientRequest;
import be.pxl.recipe.dto.response.IngredientResponse;
import be.pxl.recipe.exception.ForbiddenException;
import be.pxl.recipe.service.IngredientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(IngredientController.class)
class IngredientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IngredientService ingredientService;

    @Test
    void create_validRequest_returns201() throws Exception {
        when(ingredientService.create(eq("MEDEWERKER"), any(IngredientRequest.class)))
                .thenReturn(new IngredientResponse(3L, "Bloem", "g"));

        mockMvc.perform(post("/api/ingredients")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Bloem\", \"unit\": \"g\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.name").value("Bloem"));
    }

    @Test
    void create_blankUnit_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/ingredients")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Bloem\", \"unit\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("unit: Eenheid is verplicht"));

        verify(ingredientService, never()).create(any(), any());
    }

    @Test
    void create_notMedewerker_returns403() throws Exception {
        when(ingredientService.create(eq("KLANT"), any(IngredientRequest.class))).thenThrow(new ForbiddenException("MEDEWERKER"));

        mockMvc.perform(post("/api/ingredients")
                        .header("X-User-Role", "KLANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Bloem\", \"unit\": \"g\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void findAll_returns200() throws Exception {
        when(ingredientService.findAll()).thenReturn(List.of(new IngredientResponse(1L, "Rijst", "g")));

        mockMvc.perform(get("/api/ingredients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Rijst"));
    }
}
