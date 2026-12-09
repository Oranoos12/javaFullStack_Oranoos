package be.pxl.recipe;

import be.pxl.recipe.dto.response.IngredientCreatedEvent;
import be.pxl.recipe.repository.IngredientRepository;
import be.pxl.recipe.repository.RecipeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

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
class RecipeIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private IngredientRepository ingredientRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void cleanDatabase() {
        recipeRepository.deleteAll();
        ingredientRepository.deleteAll();
    }

    private Long createIngredient(String name, String unit) throws Exception {
        mockMvc.perform(post("/api/ingredients")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\", \"unit\": \"" + unit + "\"}"))
                .andExpect(status().isCreated());
        return ingredientRepository.findAll().stream()
                .filter(ingredient -> ingredient.getName().equals(name))
                .findFirst().orElseThrow().getId();
    }

    @Test
    void createIngredient_savesInDatabaseAndPublishesEvent() throws Exception {
        createIngredient("Bloem", "g");

        assertEquals(1, ingredientRepository.count());
        verify(rabbitTemplate).convertAndSend(eq("ingredient.created"), eq(""), any(IngredientCreatedEvent.class));
    }

    @Test
    void createRecipe_thenFindByIdShowsIngredientNames() throws Exception {
        Long pastaId = createIngredient("Pasta", "g");
        String recipeJson = """
                {
                  "name": "Pasta pesto",
                  "prepTimeMinutes": 20,
                  "persons": 2,
                  "week": "2026-W50",
                  "allergens": ["GLUTEN"],
                  "ingredients": [{"ingredientId": %d, "quantityPerPerson": 125}]
                }
                """.formatted(pastaId);

        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recipeJson))
                .andExpect(status().isCreated());
        Long recipeId = recipeRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/recipes/" + recipeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pasta pesto"))
                .andExpect(jsonPath("$.allergens[0]").value("GLUTEN"))
                .andExpect(jsonPath("$.ingredients[0].name").value("Pasta"))
                .andExpect(jsonPath("$.ingredients[0].unit").value("g"));

        mockMvc.perform(get("/api/recipes").param("week", "2026-W50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void createRecipe_unknownIngredient_returns404AndSavesNothing() throws Exception {
        String recipeJson = """
                {
                  "name": "Pasta pesto",
                  "prepTimeMinutes": 20,
                  "persons": 2,
                  "week": "2026-W50",
                  "ingredients": [{"ingredientId": 999, "quantityPerPerson": 125}]
                }
                """;

        mockMvc.perform(post("/api/recipes")
                        .header("X-User-Role", "MEDEWERKER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recipeJson))
                .andExpect(status().isNotFound());

        assertEquals(0, recipeRepository.count());
    }
}
