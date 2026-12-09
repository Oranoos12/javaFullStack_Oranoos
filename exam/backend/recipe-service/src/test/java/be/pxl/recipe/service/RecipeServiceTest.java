package be.pxl.recipe.service;

import be.pxl.recipe.dto.request.RecipeIngredientRequest;
import be.pxl.recipe.dto.request.RecipeRequest;
import be.pxl.recipe.dto.response.RecipeResponse;
import be.pxl.recipe.exception.ForbiddenException;
import be.pxl.recipe.exception.IngredientNotFoundException;
import be.pxl.recipe.exception.RecipeNotFoundException;
import be.pxl.recipe.model.Allergen;
import be.pxl.recipe.model.Ingredient;
import be.pxl.recipe.model.Recipe;
import be.pxl.recipe.model.RecipeIngredient;
import be.pxl.recipe.repository.IngredientRepository;
import be.pxl.recipe.repository.RecipeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

    @Mock
    private RecipeRepository recipeRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @InjectMocks
    private RecipeService recipeService;

    private Ingredient createIngredient(Long id, String name, String unit) {
        Ingredient ingredient = new Ingredient();
        ingredient.setId(id);
        ingredient.setName(name);
        ingredient.setUnit(unit);
        return ingredient;
    }

    private Recipe createRecipe(Long id, String name, String week) {
        Recipe recipe = new Recipe();
        recipe.setId(id);
        recipe.setName(name);
        recipe.setDescription("Lekker");
        recipe.setPrepTimeMinutes(30);
        recipe.setPersons(2);
        recipe.setWeek(week);
        recipe.getAllergens().add(Allergen.GLUTEN);
        recipe.getIngredients().add(new RecipeIngredient(10L, 100));
        return recipe;
    }

    private RecipeRequest createRequest(List<Allergen> allergens) {
        return new RecipeRequest("Pasta pesto", "Snel klaar", 20, 2, "2026-W50", allergens,
                List.of(new RecipeIngredientRequest(10L, 125)));
    }

    @Test
    void findAll_withoutWeek_returnsAllRecipes() {
        when(recipeRepository.findAll()).thenReturn(List.of(createRecipe(1L, "Pasta", "2026-W50")));
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(createIngredient(10L, "Pasta", "g")));

        List<RecipeResponse> result = recipeService.findAll(null);

        assertEquals(1, result.size());
        verify(recipeRepository, never()).findByWeek(any());
    }

    @Test
    void findAll_blankWeek_returnsAllRecipes() {
        when(recipeRepository.findAll()).thenReturn(List.of());

        recipeService.findAll(" ");

        verify(recipeRepository).findAll();
        verify(recipeRepository, never()).findByWeek(any());
    }

    @Test
    void findAll_withWeek_returnsOnlyThatWeek() {
        when(recipeRepository.findByWeek("2026-W50")).thenReturn(List.of(createRecipe(1L, "Pasta", "2026-W50")));
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(createIngredient(10L, "Pasta", "g")));

        List<RecipeResponse> result = recipeService.findAll("2026-W50");

        assertEquals(1, result.size());
        assertEquals("2026-W50", result.get(0).week());
        verify(recipeRepository, never()).findAll();
    }

    @Test
    void findById_existingRecipe_returnsIngredientNamesAndUnits() {
        when(recipeRepository.findById(1L)).thenReturn(Optional.of(createRecipe(1L, "Pasta", "2026-W50")));
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(createIngredient(10L, "Spaghetti", "g")));

        RecipeResponse response = recipeService.findById(1L);

        assertEquals("Pasta", response.name());
        assertEquals(List.of(Allergen.GLUTEN), response.allergens());
        assertEquals("Spaghetti", response.ingredients().get(0).name());
        assertEquals("g", response.ingredients().get(0).unit());
        assertEquals(100, response.ingredients().get(0).quantityPerPerson());
    }

    @Test
    void findById_unknownRecipe_throwsNotFound() {
        when(recipeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecipeNotFoundException.class, () -> recipeService.findById(99L));
    }

    @Test
    void create_medewerker_savesRecipeWithAllFields() {
        when(ingredientRepository.existsById(10L)).thenReturn(true);
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(createIngredient(10L, "Pasta", "g")));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(invocation -> {
            Recipe recipe = invocation.getArgument(0);
            recipe.setId(5L);
            return recipe;
        });

        RecipeResponse response = recipeService.create("MEDEWERKER", createRequest(List.of(Allergen.GLUTEN, Allergen.NOTEN)));

        ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
        verify(recipeRepository).save(captor.capture());
        Recipe saved = captor.getValue();
        assertEquals("Pasta pesto", saved.getName());
        assertEquals("Snel klaar", saved.getDescription());
        assertEquals(20, saved.getPrepTimeMinutes());
        assertEquals(2, saved.getPersons());
        assertEquals("2026-W50", saved.getWeek());
        assertEquals(2, saved.getAllergens().size());
        assertEquals(1, saved.getIngredients().size());
        assertEquals(125, saved.getIngredients().get(0).getQuantityPerPerson());
        assertEquals(5L, response.id());
    }

    @Test
    void create_withoutAllergens_savesEmptyAllergenList() {
        when(ingredientRepository.existsById(10L)).thenReturn(true);
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(createIngredient(10L, "Pasta", "g")));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RecipeResponse response = recipeService.create("MEDEWERKER", createRequest(null));

        assertTrue(response.allergens().isEmpty());
    }

    @Test
    void create_notMedewerker_throwsForbiddenAndNeverSaves() {
        assertThrows(ForbiddenException.class, () -> recipeService.create("KLANT", createRequest(null)));

        verifyNoInteractions(recipeRepository, ingredientRepository);
    }

    @Test
    void create_unknownIngredient_throwsAndNeverSaves() {
        when(ingredientRepository.existsById(10L)).thenReturn(false);

        IngredientNotFoundException exception = assertThrows(IngredientNotFoundException.class,
                () -> recipeService.create("MEDEWERKER", createRequest(null)));

        assertEquals("Ingrediënt met id 10 bestaat niet.", exception.getMessage());
        verify(recipeRepository, never()).save(any());
    }

    @Test
    void update_existingRecipe_overwritesFields() {
        Recipe existing = createRecipe(1L, "Oude naam", "2026-W49");
        when(recipeRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(ingredientRepository.existsById(10L)).thenReturn(true);
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(createIngredient(10L, "Pasta", "g")));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RecipeResponse response = recipeService.update("MEDEWERKER", 1L, createRequest(List.of(Allergen.NOTEN)));

        ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
        verify(recipeRepository).save(captor.capture());
        assertEquals("Pasta pesto", captor.getValue().getName());
        assertEquals("2026-W50", captor.getValue().getWeek());
        assertEquals(1, captor.getValue().getAllergens().size());
        assertTrue(captor.getValue().getAllergens().contains(Allergen.NOTEN));
        assertEquals(1L, response.id());
    }

    @Test
    void update_unknownRecipe_throwsAndNeverSaves() {
        when(recipeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecipeNotFoundException.class, () -> recipeService.update("MEDEWERKER", 99L, createRequest(null)));

        verify(recipeRepository, never()).save(any());
    }

    @Test
    void update_notMedewerker_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> recipeService.update(null, 1L, createRequest(null)));

        verifyNoInteractions(recipeRepository);
    }
}
