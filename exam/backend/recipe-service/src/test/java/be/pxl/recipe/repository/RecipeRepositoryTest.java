package be.pxl.recipe.repository;

import be.pxl.recipe.model.Allergen;
import be.pxl.recipe.model.Ingredient;
import be.pxl.recipe.model.Recipe;
import be.pxl.recipe.model.RecipeIngredient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@Transactional
class RecipeRepositoryTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private IngredientRepository ingredientRepository;

    @BeforeEach
    void cleanDatabase() {
        recipeRepository.deleteAll();
        ingredientRepository.deleteAll();
    }

    private Recipe createRecipe(String name, String week) {
        Recipe recipe = new Recipe();
        recipe.setName(name);
        recipe.setPrepTimeMinutes(30);
        recipe.setPersons(2);
        recipe.setWeek(week);
        recipe.getAllergens().add(Allergen.GLUTEN);
        recipe.getAllergens().add(Allergen.EI);
        recipe.getIngredients().add(new RecipeIngredient(10L, 100));
        return recipe;
    }

    @Test
    void savesRecipeWithAllergensAndIngredients() {
        Recipe saved = recipeRepository.save(createRecipe("Pannenkoeken", "2026-W50"));

        assertNotNull(saved.getId());
        Recipe found = recipeRepository.findById(saved.getId()).orElseThrow();
        assertEquals("Pannenkoeken", found.getName());
        assertEquals(2, found.getAllergens().size());
        assertTrue(found.getAllergens().contains(Allergen.EI));
        assertEquals(10L, found.getIngredients().get(0).getIngredientId());
    }

    @Test
    void findByWeek_returnsOnlyRecipesOfThatWeek() {
        recipeRepository.save(createRecipe("Pasta", "2026-W50"));
        recipeRepository.save(createRecipe("Curry", "2026-W50"));
        recipeRepository.save(createRecipe("Soep", "2026-W51"));

        List<Recipe> result = recipeRepository.findByWeek("2026-W50");

        assertEquals(2, result.size());
    }

    @Test
    void findByWeek_unknownWeek_returnsEmptyList() {
        recipeRepository.save(createRecipe("Pasta", "2026-W50"));

        assertTrue(recipeRepository.findByWeek("2027-W01").isEmpty());
    }

    @Test
    void savesIngredient() {
        Ingredient ingredient = new Ingredient();
        ingredient.setName("Bloem");
        ingredient.setUnit("g");

        Ingredient saved = ingredientRepository.save(ingredient);

        assertNotNull(saved.getId());
        assertTrue(ingredientRepository.existsById(saved.getId()));
    }
}
