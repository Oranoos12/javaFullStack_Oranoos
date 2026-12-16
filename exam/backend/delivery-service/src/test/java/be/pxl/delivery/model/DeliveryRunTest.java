package be.pxl.delivery.model;

import be.pxl.delivery.exception.RunNotStartedException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryRunTest {

    private DeliveryRun createRunWithStops() {
        DeliveryRun run = new DeliveryRun(7L, "chauffeur");
        run.addStop(1L, "Straat 1, 3500 Hasselt");
        run.addStop(2L, "Straat 2, 3500 Hasselt");
        return run;
    }

    @Test
    void newRun_isPlanned() {
        assertEquals(RunStatus.PLANNED, new DeliveryRun(7L, "chauffeur").getStatus());
    }

    @Test
    void addStop_addsOpenStop() {
        DeliveryRun run = createRunWithStops();

        assertEquals(2, run.getStops().size());
        assertFalse(run.getStops().get(0).isDelivered());
        assertEquals("Straat 1, 3500 Hasselt", run.findStop(1L).getAddress());
    }

    @Test
    void addStop_doneRun_becomesPlannedAgain() {
        DeliveryRun run = new DeliveryRun(7L, "chauffeur");
        run.setStatus(RunStatus.DONE);

        run.addStop(3L, "Straat 3");

        assertEquals(RunStatus.PLANNED, run.getStatus());
    }

    @Test
    void removeStop_removesOnlyThatOrder() {
        DeliveryRun run = createRunWithStops();

        run.removeStop(1L);

        assertEquals(1, run.getStops().size());
        assertNull(run.findStop(1L));
        assertEquals(2L, run.getStops().get(0).getOrderId());
    }

    @Test
    void removeStop_unknownOrder_changesNothing() {
        DeliveryRun run = createRunWithStops();

        run.removeStop(99L);

        assertEquals(2, run.getStops().size());
    }

    @Test
    void findStop_unknownOrder_returnsNull() {
        assertNull(createRunWithStops().findStop(99L));
    }

    @Test
    void start_plannedRun_becomesInProgress() {
        DeliveryRun run = createRunWithStops();

        run.start();

        assertEquals(RunStatus.IN_PROGRESS, run.getStatus());
    }

    @Test
    void start_doneRun_staysDone() {
        DeliveryRun run = createRunWithStops();
        run.setStatus(RunStatus.DONE);

        run.start();

        assertEquals(RunStatus.DONE, run.getStatus());
    }

    @Test
    void markDelivered_oneOfTwo_runStaysInProgress() {
        DeliveryRun run = createRunWithStops();
        run.start();

        run.markDelivered(1L);

        assertTrue(run.findStop(1L).isDelivered());
        assertFalse(run.allDelivered());
        assertEquals(RunStatus.IN_PROGRESS, run.getStatus());
    }

    @Test
    void markDelivered_lastStop_runBecomesDone() {
        DeliveryRun run = createRunWithStops();
        run.start();

        run.markDelivered(1L);
        run.markDelivered(2L);

        assertTrue(run.allDelivered());
        assertEquals(RunStatus.DONE, run.getStatus());
    }

    @Test
    void markDelivered_unknownOrder_deliversNothing() {
        DeliveryRun run = createRunWithStops();
        run.start();

        run.markDelivered(99L);

        assertEquals(List.of(1L, 2L), run.openOrderIds());
    }

    @Test
    void markDelivered_runNotStarted_throwsAndDeliversNothing() {
        DeliveryRun run = createRunWithStops();

        assertThrows(RunNotStartedException.class, () -> run.markDelivered(1L));

        assertEquals(List.of(1L, 2L), run.openOrderIds());
    }

    @Test
    void openOrderIds_returnsOnlyUndeliveredOrders() {
        DeliveryRun run = createRunWithStops();
        run.start();
        run.markDelivered(1L);

        assertEquals(List.of(2L), run.openOrderIds());
    }
}
