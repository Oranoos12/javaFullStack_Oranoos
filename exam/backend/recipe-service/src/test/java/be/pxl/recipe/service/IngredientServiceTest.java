package be.pxl.recipe.service;

import be.pxl.recipe.dto.request.IngredientRequest;
import be.pxl.recipe.dto.response.IngredientCreatedEvent;
import be.pxl.recipe.dto.response.IngredientResponse;
import be.pxl.recipe.exception.ForbiddenException;
import be.pxl.recipe.model.Ingredient;
import be.pxl.recipe.repository.IngredientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IngredientServiceTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private IngredientService ingredientService;

    private void mockSaveWithId(Long id) {
        when(ingredientRepository.save(any(Ingredient.class))).thenAnswer(invocation -> {
            Ingredient ingredient = invocation.getArgument(0);
            ingredient.setId(id);
            return ingredient;
        });
    }

    @Test
    void create_medewerker_savesIngredient() {
        mockSaveWithId(3L);

        IngredientResponse response = ingredientService.create("MEDEWERKER", new IngredientRequest("Bloem", "g"));

        ArgumentCaptor<Ingredient> captor = ArgumentCaptor.forClass(Ingredient.class);
        verify(ingredientRepository).save(captor.capture());
        assertEquals("Bloem", captor.getValue().getName());
        assertEquals("g", captor.getValue().getUnit());
        assertEquals(new IngredientResponse(3L, "Bloem", "g"), response);
    }

    @Test
    void create_medewerker_publishesIngredientCreatedEvent() {
        mockSaveWithId(3L);

        ingredientService.create("MEDEWERKER", new IngredientRequest("Bloem", "g"));

        ArgumentCaptor<IngredientCreatedEvent> captor = ArgumentCaptor.forClass(IngredientCreatedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("ingredient.created"), eq(""), captor.capture());
        assertEquals(new IngredientCreatedEvent(3L, "Bloem", "g"), captor.getValue());
    }

    @Test
    void create_brokerDown_stillReturnsIngredient() {
        mockSaveWithId(3L);
        doThrow(new AmqpException("broker down")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(Object.class));

        IngredientResponse response = ingredientService.create("MEDEWERKER", new IngredientRequest("Bloem", "g"));

        assertEquals(3L, response.id());
    }

    @Test
    void create_notMedewerker_throwsForbiddenAndNeverSaves() {
        ForbiddenException exception = assertThrows(ForbiddenException.class,
                () -> ingredientService.create("KLANT", new IngredientRequest("Bloem", "g")));

        assertEquals("Enkel de rol MEDEWERKER mag dit doen.", exception.getMessage());
        verifyNoInteractions(ingredientRepository, rabbitTemplate);
    }

    @Test
    void findAll_returnsAllIngredients() {
        Ingredient ingredient = new Ingredient();
        ingredient.setId(1L);
        ingredient.setName("Rijst");
        ingredient.setUnit("g");
        when(ingredientRepository.findAll()).thenReturn(List.of(ingredient));

        List<IngredientResponse> result = ingredientService.findAll();

        assertEquals(List.of(new IngredientResponse(1L, "Rijst", "g")), result);
    }
}
