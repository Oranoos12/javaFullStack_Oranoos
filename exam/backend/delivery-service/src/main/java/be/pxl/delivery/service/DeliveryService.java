package be.pxl.delivery.service;



import be.pxl.delivery.dto.event.DeliveryStartedEvent;
import be.pxl.delivery.dto.event.OrderCancelledEvent;
import be.pxl.delivery.dto.event.OrderConfirmedEvent;
import be.pxl.delivery.dto.event.OrderDeliveredEvent;
import be.pxl.delivery.dto.response.RunResponse;
import be.pxl.delivery.dto.response.RunStopResponse;
import be.pxl.delivery.dto.request.SlotRequest;
import be.pxl.delivery.dto.response.SlotAvailabilityResponse;
import be.pxl.delivery.dto.response.SlotResponse;
import be.pxl.delivery.exception.ForbiddenException;
import be.pxl.delivery.exception.RunNotFoundException;
import be.pxl.delivery.exception.SlotNotFoundException;
import be.pxl.delivery.exception.StopNotFoundException;
import be.pxl.delivery.model.DeliveryRun;
import be.pxl.delivery.model.DeliverySlot;
import be.pxl.delivery.model.RunStatus;
import be.pxl.delivery.model.RunStop;
import be.pxl.delivery.repository.DeliveryRunRepository;
import be.pxl.delivery.repository.DeliverySlotRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class DeliveryService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryService.class);

    public static final String DEFAULT_DRIVER = "chauffeur";

    private final DeliverySlotRepository slotRepository;
    private final DeliveryRunRepository runRepository;
    private final RabbitTemplate rabbitTemplate;

    public DeliveryService(DeliverySlotRepository slotRepository,
                           DeliveryRunRepository runRepository,
                           RabbitTemplate rabbitTemplate) {
        this.slotRepository = slotRepository;
        this.runRepository = runRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    public List<SlotResponse> findSlots() {
        List<SlotResponse> result = new ArrayList<>();

        for (DeliverySlot slot : slotRepository.findAllByOrderByDateAscStartTimeAsc()) {
            result.add(toResponse(slot));
        }

        return result;
    }

    public SlotResponse createSlot(String role, SlotRequest request) {
        if (!"MEDEWERKER".equals(role)) {
            throw new ForbiddenException(
                    "Enkel de rol MEDEWERKER mag leverslots aanmaken."
            );
        }

        DeliverySlot slot = new DeliverySlot(
                request.date(),
                request.startTime(),
                request.endTime(),
                request.capacity()
        );

        return toResponse(slotRepository.save(slot));
    }

    public SlotAvailabilityResponse checkSlot(Long slotId) {
        DeliverySlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new SlotNotFoundException(slotId));
        return new SlotAvailabilityResponse(slotId, slot.hasRoom() && !runStarted(slotId));
    }

    private boolean runStarted(Long slotId) {
        Optional<DeliveryRun> run = runRepository.findBySlotId(slotId);
        return run.isPresent() && run.get().getStatus() != RunStatus.PLANNED;
    }

    public List<RunResponse> findMyRuns(String role, String driverId) {
        checkChauffeur(role);

        List<RunResponse> result = new ArrayList<>();

        for (DeliveryRun run : runRepository.findByDriverId(driverId)) {
            result.add(toResponse(run));
        }

        return result;
    }

    public RunResponse startRun(String role, String driverId, Long runId) {
        checkChauffeur(role);

        DeliveryRun run = getOwnRun(driverId, runId);
        if (run.getStatus() != RunStatus.PLANNED) {
            return toResponse(run);
        }
        run.start();
        DeliveryRun saved = runRepository.save(run);

        log.info("Rit {} gestart", runId);
        publish("delivery.started", new DeliveryStartedEvent(saved.getId(), saved.openOrderIds()));

        return toResponse(saved);
    }

    public RunResponse markDelivered(String role,
                                     String driverId,
                                     Long runId,
                                     Long orderId) {

        checkChauffeur(role);
        DeliveryRun run = getOwnRun(driverId, runId);

        RunStop stop = run.findStop(orderId);
        if (stop == null) {
            throw new StopNotFoundException(runId, orderId);
        }
        if (stop.isDelivered()) {
            return toResponse(run);
        }

        run.markDelivered(orderId);
        DeliveryRun saved = runRepository.save(run);

        log.info("Bestelling {} geleverd in rit {}", orderId, runId);
        publish("delivery.completed", new OrderDeliveredEvent(orderId));
        return toResponse(saved);
    }
    @Transactional

    public void planOrder(OrderConfirmedEvent event) {
        Optional<DeliverySlot> slot = slotRepository.findById(event.slotId());

        if (slot.isPresent()) {
            if (!slot.get().hasRoom()) {
                log.warn("Leverslot {} is vol, bestelling {} wordt toch ingepland", event.slotId(), event.orderId());
            }
            slot.get().book();
            slotRepository.save(slot.get());
        }

        DeliveryRun run = runRepository.findBySlotId(event.slotId())
                .orElse(new DeliveryRun(event.slotId(), DEFAULT_DRIVER));

        run.addStop(event.orderId(), event.address());
        runRepository.save(run);
        log.info("Bestelling {} ingepland in leverslot {}", event.orderId(), event.slotId());
    }

    @Transactional
    public void cancelOrder(OrderCancelledEvent event) {
        Optional<DeliverySlot> slot = slotRepository.findById(event.slotId());

        if (slot.isPresent()) {
            slot.get().release();
            slotRepository.save(slot.get());
        }

        Optional<DeliveryRun> run = runRepository.findBySlotId(event.slotId());

        if (run.isPresent()) {
            run.get().removeStop(event.orderId());
            runRepository.save(run.get());
        }
        log.info("Bestelling {} uit leverslot {} gehaald", event.orderId(), event.slotId());
    }

    private void checkChauffeur(String role) {
        if (!"CHAUFFEUR".equals(role)) {
            throw new ForbiddenException(
                    "Enkel de rol CHAUFFEUR mag ritten beheren."
            );
        }
    }

    private DeliveryRun getOwnRun(String driverId, Long runId) {

        DeliveryRun run = runRepository.findById(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (!run.getDriverId().equals(driverId)) {
            throw new ForbiddenException(
                    "Deze rit hoort niet bij jou."
            );
        }

        return run;
    }

    private void publish(String exchange, Object event) {

        try {
            rabbitTemplate.convertAndSend(exchange, "", event);
        } catch (AmqpException e) {
            log.warn("Broker onbereikbaar, event {} niet verstuurd", exchange);
        }}

    private SlotResponse toResponse(DeliverySlot slot) {

        return new SlotResponse(
                slot.getId(),
                slot.getDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getCapacity(),
                slot.getBooked(),
                runStarted(slot.getId()) ? 0 : slot.freePlaces()
        );
    }

    private RunResponse toResponse(DeliveryRun run) {

        List<RunStopResponse> stops = new ArrayList<>();

        for (RunStop stop : run.getStops()) {
            stops.add(
                    new RunStopResponse(
                            stop.getOrderId(),
                            stop.getAddress(),
                            stop.isDelivered()
                    )
            );
        }

        return new RunResponse(
                run.getId(),
                run.getSlotId(),
                run.getDriverId(),
                run.getStatus(),
                stops
        );
    }
}