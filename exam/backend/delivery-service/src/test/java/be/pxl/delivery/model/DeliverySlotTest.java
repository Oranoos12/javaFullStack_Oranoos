package be.pxl.delivery.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliverySlotTest {

    private DeliverySlot createSlot(int capacity) {
        return new DeliverySlot(LocalDate.of(2026, 12, 10), LocalTime.of(17, 0), LocalTime.of(19, 0), capacity);
    }

    @Test
    void newSlot_hasRoomAndNothingBooked() {
        DeliverySlot slot = createSlot(2);

        assertTrue(slot.hasRoom());
        assertEquals(0, slot.getBooked());
        assertEquals(2, slot.freePlaces());
    }

    @Test
    void book_raisesBookedAndLowersFreePlaces() {
        DeliverySlot slot = createSlot(2);

        slot.book();

        assertEquals(1, slot.getBooked());
        assertEquals(1, slot.freePlaces());
    }

    @Test
    void book_fullSlot_hasNoRoomAndCountsOverCapacity() {
        DeliverySlot slot = createSlot(2);
        slot.book();
        slot.book();

        slot.book();

        assertFalse(slot.hasRoom());
        assertEquals(3, slot.getBooked());
        assertEquals(0, slot.freePlaces());
    }

    @Test
    void release_lowersBooked() {
        DeliverySlot slot = createSlot(2);
        slot.book();

        slot.release();

        assertEquals(0, slot.getBooked());
    }

    @Test
    void release_emptySlot_neverGoesBelowZero() {
        DeliverySlot slot = createSlot(2);

        slot.release();

        assertEquals(0, slot.getBooked());
    }
}
