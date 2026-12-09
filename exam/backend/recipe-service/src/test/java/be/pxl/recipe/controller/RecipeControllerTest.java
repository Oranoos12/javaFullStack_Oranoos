package be.pxl.recipe.controller;

import be.pxl.recipe.dto.request.RecipeRequest;
import be.pxl.recipe.dto.response.RecipeIngredientResponse;
import be.pxl.recipe.dto.response.RecipeResponse;
import be.pxl.recipe.exception.ForbiddenException;
import be.pxl.recipe.exception.IngredientNotFoundException;
import be.pxl.recipe.exception.RecipeNotFoundException;
import be.pxl.recipe.model.Allergen;
import be.pxl.recipe.service.RecipeService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RecipeController.class)
class RecipeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecipeService recipeService;

    private static final String VALID_JSON = """
            {
              "name": "Pasta pesto",
              "description": "Snel klaar",
              "prepTimeMinutes": 20,
              "persons": 2,
              "week": "2026-W50",
              "allergens": ["GLUTEN", "NOTEN"],
              "ingredients": [{"ingredientId": 10, "quantityPerPerson": 125}]
            }
            """;

    private static final String NO_INGREDIENTS_JSON = """
            {
              "name": "Pasta pesto",
              "prepTimeMinutes": 20,
              "persons": 2,
              "week": "2026-W50",
              "ingredients": []
            }
            """;

    private static final String ZERO_QUANTITY_JSON = """
            {
              "name": "Pasta pesto",
              "prepTimeMinutes": 20,
              "persons": 2,
              "week": "2026-W50",
              "ingredients": [{"ingredientId": 10, "quantityPerPerson": 0}]
            }
            """;

    private static final String BLANK_NAME_JSON = """
            {
              "name": "",
              "prepTimeMinutes": 20,
              "persons": 2,
              "week": "2026-W50",
              "ingredients": [{"ingredientId": 10, "quantityPerPerson": 125}]
            }
            """;

    private RecipeResponse createResponse(Long id) {
        return new RecipeResponse(id, "Pasta pesto", "Snel klaar", 20, 2, "2026-W50",
                List.of(Allergen.GLUTEN), List.of(new RecipeIngredientResponse(10L, "Pasta", "g", 125)));
    }

    @Test
    void findAll_withWeek_returns200() throws Exception {
        when(recipeService.findAll("2026-W50")).thenReturn(List.of(createResponse(1L)));

        mockMvc.perform(get("/api/recipes").param("week", "2026-W50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Pasta pesto"))
                .andExpect(jsonPath("$[0].allergens[0]").value("GLUTEN"));
    }

    @Test
    void findAll_withoutWeek_passesNull() throws Exception {
        when(recipeService.findAll(null)).thenReturn(List.of());

        mockMvc.perform(get("/api/recipes"))
                .andExpect(status().isOk());

        verify(recipeService).findAll(null);
    }

    @Test
    void findById_existingRecipe_returns200() throws Exception {
        when(recipeService.findById(1L)).thenReturn(createResponse(1L));

        mockMvc.perform(get("/api/recipes/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients[0].name").value("Pasta"))
                .andExpect(jsonPath("$.ingredients[0].quantityPerPerson").value(125.0));
    }

    @Test
    void findById_unknownRecipe_returns404() throws Exception {
        when(recipeService.findById(99L)).thenThrow(new RecipeNotFoundException(99L));

        mockMvc.perform(get("/api/recipes/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Recept met id 99 bestaat niet."));
    }

    @Test
    void create_validRequest_returns201() throws Exception {
        when(recipeService.create(eq("MEDEWERKER"), any(RecipeRequest.class))).thenReturn(createResponse(5L));

        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void create_noIngredients_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NO_INGREDIENTS_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("ingredients: Een recept heeft minstens één ingrediënt"));

        verify(recipeService, never()).create(any(), any());
    }

    @Test
    void create_zeroQuantity_returns400AndNeverCallsService() throws Exception {
        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ZERO_QUANTITY_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verify(recipeService, never()).create(any(), any());
    }

    @Test
    void create_blankName_returns400() throws Exception {
        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BLANK_NAME_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("name: Naam is verplicht"));

        verify(recipeService, never()).create(any(), any());
    }

    @Test
    void create_notMedewerker_returns403() throws Exception {
        when(recipeService.create(eq("KLANT"), any(RecipeRequest.class))).thenThrow(new ForbiddenException("MEDEWERKER"));

        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "KLANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void create_unknownIngredient_returns404() throws Exception {
        when(recipeService.create(any(), any(RecipeRequest.class))).thenThrow(new IngredientNotFoundException(10L));

        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Ingrediënt met id 10 bestaat niet."));
    }

    @Test
    void update_validRequest_returns200() throws Exception {
        when(recipeService.update(eq("MEDEWERKER"), eq(1L), any(RecipeRequest.class))).thenReturn(createResponse(1L));

        mockMvc.perform(put("/api/recipes/1")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }
}
