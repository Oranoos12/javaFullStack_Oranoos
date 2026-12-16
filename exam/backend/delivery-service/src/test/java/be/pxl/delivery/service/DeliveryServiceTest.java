package be.pxl.delivery.service;

import be.pxl.delivery.dto.event.DeliveryStartedEvent;
import be.pxl.delivery.dto.event.OrderCancelledEvent;
import be.pxl.delivery.dto.event.OrderConfirmedEvent;
import be.pxl.delivery.dto.event.OrderDeliveredEvent;
import be.pxl.delivery.dto.request.SlotRequest;
import be.pxl.delivery.dto.response.RunResponse;
import be.pxl.delivery.dto.response.SlotAvailabilityResponse;
import be.pxl.delivery.dto.response.SlotResponse;
import be.pxl.delivery.exception.ForbiddenException;
import be.pxl.delivery.exception.RunNotFoundException;
import be.pxl.delivery.exception.RunNotStartedException;
import be.pxl.delivery.exception.SlotNotFoundException;
import be.pxl.delivery.exception.StopNotFoundException;
import be.pxl.delivery.model.DeliveryRun;
import be.pxl.delivery.model.DeliverySlot;
import be.pxl.delivery.model.RunStatus;
import be.pxl.delivery.repository.DeliveryRunRepository;
import be.pxl.delivery.repository.DeliverySlotRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock
    private DeliverySlotRepository slotRepository;

    @Mock
    private DeliveryRunRepository runRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private DeliveryService deliveryService;

    private DeliverySlot createSlot(Long id, int capacity, int booked) {
        DeliverySlot slot = new DeliverySlot(LocalDate.of(2026, 12, 10), LocalTime.of(17, 0), LocalTime.of(19, 0), capacity);
        slot.setId(id);
        slot.setBooked(booked);
        return slot;
    }

    private DeliveryRun startedRun() {
        DeliveryRun run = createRun(3L, "chauffeur");
        run.start();
        return run;
    }

    private DeliveryRun createRun(Long id, String driverId) {
        DeliveryRun run = new DeliveryRun(7L, driverId);
        run.setId(id);
        run.addStop(1L, "Straat 1");
        run.addStop(2L, "Straat 2");
        return run;
    }

    private OrderConfirmedEvent confirmedEvent(Long orderId) {
        return new OrderConfirmedEvent(orderId, "klant-1", 7L, "Straat " + orderId, 2);
    }

    @Test
    void findSlots_returnsSlotsWithFreePlaces() {
        when(slotRepository.findAllByOrderByDateAscStartTimeAsc()).thenReturn(List.of(createSlot(7L, 5, 3)));

        List<SlotResponse> result = deliveryService.findSlots();

        assertEquals(1, result.size());
        assertEquals(3, result.get(0).booked());
        assertEquals(2, result.get(0).freePlaces());
    }

    @Test
    void createSlot_medewerker_savesSlot() {
        when(slotRepository.save(any(DeliverySlot.class))).thenAnswer(invocation -> {
            DeliverySlot slot = invocation.getArgument(0);
            slot.setId(9L);
            return slot;
        });
        SlotRequest request = new SlotRequest(LocalDate.of(2026, 12, 12), LocalTime.of(12, 0), LocalTime.of(14, 0), 4);

        SlotResponse response = deliveryService.createSlot("MEDEWERKER", request);

        ArgumentCaptor<DeliverySlot> captor = ArgumentCaptor.forClass(DeliverySlot.class);
        verify(slotRepository).save(captor.capture());
        assertEquals(LocalDate.of(2026, 12, 12), captor.getValue().getDate());
        assertEquals(LocalTime.of(12, 0), captor.getValue().getStartTime());
        assertEquals(4, captor.getValue().getCapacity());
        assertEquals(9L, response.id());
        assertEquals(4, response.freePlaces());
    }

    @Test
    void createSlot_notMedewerker_throwsForbiddenAndNeverSaves() {
        SlotRequest request = new SlotRequest(LocalDate.of(2026, 12, 12), LocalTime.of(12, 0), LocalTime.of(14, 0), 4);

        assertThrows(ForbiddenException.class, () -> deliveryService.createSlot("CHAUFFEUR", request));

        verifyNoInteractions(slotRepository);
    }

    @Test
    void checkSlot_slotWithRoom_isAvailable() {
        when(slotRepository.findById(7L)).thenReturn(Optional.of(createSlot(7L, 5, 4)));

        SlotAvailabilityResponse response = deliveryService.checkSlot(7L);

        assertTrue(response.available());
    }

    @Test
    void checkSlot_fullSlot_isNotAvailable() {
        when(slotRepository.findById(7L)).thenReturn(Optional.of(createSlot(7L, 5, 5)));

        SlotAvailabilityResponse response = deliveryService.checkSlot(7L);

        assertEquals(new SlotAvailabilityResponse(7L, false), response);
    }

    @Test
    void checkSlot_unknownSlot_throwsSlotNotFound() {
        when(slotRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(SlotNotFoundException.class, () -> deliveryService.checkSlot(99L));
    }

    @Test
    void checkSlot_runAlreadyStarted_isNotAvailable() {
        DeliveryRun run = createRun(3L, "chauffeur");
        run.start();
        when(slotRepository.findById(7L)).thenReturn(Optional.of(createSlot(7L, 5, 1)));
        when(runRepository.findBySlotId(7L)).thenReturn(Optional.of(run));

        assertFalse(deliveryService.checkSlot(7L).available());
    }

    @Test
    void findMyRuns_chauffeur_returnsOwnRuns() {
        when(runRepository.findByDriverId("chauffeur")).thenReturn(List.of(createRun(3L, "chauffeur")));

        List<RunResponse> result = deliveryService.findMyRuns("CHAUFFEUR", "chauffeur");

        assertEquals(1, result.size());
        assertEquals(2, result.get(0).stops().size());
        assertEquals("Straat 1", result.get(0).stops().get(0).address());
    }

    @Test
    void findMyRuns_notChauffeur_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> deliveryService.findMyRuns("KLANT", "klant-1"));

        verifyNoInteractions(runRepository);
    }

    @Test
    void startRun_ownRun_startsAndPublishesDeliveryStarted() {
        DeliveryRun run = createRun(3L, "chauffeur");
        run.findStop(1L).setDelivered(true);
        when(runRepository.findById(3L)).thenReturn(Optional.of(run));
        when(runRepository.save(any(DeliveryRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RunResponse response = deliveryService.startRun("CHAUFFEUR", "chauffeur", 3L);

        assertEquals(RunStatus.IN_PROGRESS, response.status());
        ArgumentCaptor<DeliveryStartedEvent> captor = ArgumentCaptor.forClass(DeliveryStartedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("delivery.started"), eq(""), captor.capture());
        assertEquals(3L, captor.getValue().runId());
        assertEquals(List.of(2L), captor.getValue().orderIds());
    }

    @Test
    void startRun_alreadyStarted_publishesNothingAgain() {
        DeliveryRun run = createRun(3L, "chauffeur");
        run.start();
        when(runRepository.findById(3L)).thenReturn(Optional.of(run));

        RunResponse response = deliveryService.startRun("CHAUFFEUR", "chauffeur", 3L);

        assertEquals(RunStatus.IN_PROGRESS, response.status());
        verify(runRepository, never()).save(any());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void startRun_brokerDown_stillStartsRun() {
        when(runRepository.findById(3L)).thenReturn(Optional.of(createRun(3L, "chauffeur")));
        when(runRepository.save(any(DeliveryRun.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new AmqpException("broker down")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), any(Object.class));

        RunResponse response = deliveryService.startRun("CHAUFFEUR", "chauffeur", 3L);

        assertEquals(RunStatus.IN_PROGRESS, response.status());
    }

    @Test
    void startRun_runOfOtherDriver_throwsForbiddenAndNeverSaves() {
        when(runRepository.findById(3L)).thenReturn(Optional.of(createRun(3L, "chauffeur")));

        assertThrows(ForbiddenException.class, () -> deliveryService.startRun("CHAUFFEUR", "andere-chauffeur", 3L));

        verify(runRepository, never()).save(any());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void startRun_unknownRun_throwsNotFound() {
        when(runRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RunNotFoundException.class, () -> deliveryService.startRun("CHAUFFEUR", "chauffeur", 99L));
    }

    @Test
    void markDelivered_existingStop_savesAndPublishesDeliveryCompleted() {
        when(runRepository.findById(3L)).thenReturn(Optional.of(startedRun()));
        when(runRepository.save(any(DeliveryRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RunResponse response = deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 1L);

        assertTrue(response.stops().get(0).delivered());
        assertFalse(response.stops().get(1).delivered());
        ArgumentCaptor<OrderDeliveredEvent> captor = ArgumentCaptor.forClass(OrderDeliveredEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("delivery.completed"), eq(""), captor.capture());
        assertEquals(1L, captor.getValue().orderId());
    }

    @Test
    void markDelivered_orderNotInRun_throwsAndPublishesNothing() {
        when(runRepository.findById(3L)).thenReturn(Optional.of(createRun(3L, "chauffeur")));

        StopNotFoundException exception = assertThrows(StopNotFoundException.class,
                () -> deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 99L));

        assertEquals("Bestelling 99 zit niet in rit 3.", exception.getMessage());
        verify(runRepository, never()).save(any());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void markDelivered_alreadyDelivered_publishesNothingAgain() {
        DeliveryRun run = startedRun();
        run.markDelivered(1L);
        when(runRepository.findById(3L)).thenReturn(Optional.of(run));

        deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 1L);

        verify(runRepository, never()).save(any());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void markDelivered_runNotStarted_throwsAndPublishesNothing() {
        when(runRepository.findById(3L)).thenReturn(Optional.of(createRun(3L, "chauffeur")));

        assertThrows(RunNotStartedException.class, () -> deliveryService.markDelivered("CHAUFFEUR", "chauffeur", 3L, 1L));

        verify(runRepository, never()).save(any());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void markDelivered_notChauffeur_throwsForbidden() {
        assertThrows(ForbiddenException.class, () -> deliveryService.markDelivered("MEDEWERKER", "x", 3L, 1L));

        verifyNoInteractions(runRepository);
    }

    @Test
    void planOrder_existingSlotWithoutRun_booksSlotAndCreatesRun() {
        DeliverySlot slot = createSlot(7L, 5, 0);
        when(slotRepository.findById(7L)).thenReturn(Optional.of(slot));
        when(runRepository.findBySlotId(7L)).thenReturn(Optional.empty());

        deliveryService.planOrder(confirmedEvent(42L));

        assertEquals(1, slot.getBooked());
        verify(slotRepository).save(slot);
        ArgumentCaptor<DeliveryRun> captor = ArgumentCaptor.forClass(DeliveryRun.class);
        verify(runRepository).save(captor.capture());
        DeliveryRun run = captor.getValue();
        assertEquals(7L, run.getSlotId());
        assertEquals(DeliveryService.DEFAULT_DRIVER, run.getDriverId());
        assertEquals(42L, run.getStops().get(0).getOrderId());
        assertEquals("Straat 42", run.getStops().get(0).getAddress());
    }

    @Test
    void planOrder_existingRun_addsStopToSameRun() {
        DeliveryRun run = createRun(3L, "chauffeur");
        when(slotRepository.findById(7L)).thenReturn(Optional.of(createSlot(7L, 5, 2)));
        when(runRepository.findBySlotId(7L)).thenReturn(Optional.of(run));

        deliveryService.planOrder(confirmedEvent(42L));

        assertEquals(3, run.getStops().size());
        verify(runRepository).save(run);
    }

    @Test
    void planOrder_unknownSlot_stillPlansStop() {
        when(slotRepository.findById(7L)).thenReturn(Optional.empty());
        when(runRepository.findBySlotId(7L)).thenReturn(Optional.empty());

        deliveryService.planOrder(confirmedEvent(42L));

        verify(slotRepository, never()).save(any());
        verify(runRepository).save(any(DeliveryRun.class));
    }

    @Test
    void cancelOrder_releasesSlotAndRemovesStop() {
        DeliverySlot slot = createSlot(7L, 5, 2);
        DeliveryRun run = createRun(3L, "chauffeur");
        when(slotRepository.findById(7L)).thenReturn(Optional.of(slot));
        when(runRepository.findBySlotId(7L)).thenReturn(Optional.of(run));

        deliveryService.cancelOrder(new OrderCancelledEvent(1L, "klant-1", 7L));

        assertEquals(1, slot.getBooked());
        assertEquals(1, run.getStops().size());
        verify(slotRepository).save(slot);
        verify(runRepository).save(run);
    }

    @Test
    void cancelOrder_noSlotAndNoRun_savesNothing() {
        when(slotRepository.findById(7L)).thenReturn(Optional.empty());
        when(runRepository.findBySlotId(7L)).thenReturn(Optional.empty());

        deliveryService.cancelOrder(new OrderCancelledEvent(1L, "klant-1", 7L));

        verify(slotRepository, never()).save(any());
        verify(runRepository, never()).save(any());
    }
}
