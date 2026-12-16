package be.pxl.inventory.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StockItemTest {

    private StockItem createItem(double available, double minimum) {
        StockItem item = new StockItem();
        item.setQuantityAvailable(available);
        item.setMinimumLevel(minimum);
        return item;
    }

    @Test
    void canReserve_enoughStock_returnsTrue() {
        assertTrue(createItem(1000, 500).canReserve(400));
    }

    @Test
    void canReserve_exactlyAvailable_returnsTrue() {
        assertTrue(createItem(1000, 500).canReserve(1000));
    }

    @Test
    void canReserve_tooLittleStock_returnsFalse() {
        assertFalse(createItem(1000, 500).canReserve(1000.5));
    }

    @Test
    void reserve_lowersQuantity() {
        StockItem item = createItem(1000, 500);

        item.reserve(300);

        assertEquals(700, item.getQuantityAvailable());
    }

    @Test
    void reserve_moreThanAvailable_throwsAndKeepsQuantity() {
        StockItem item = createItem(100, 50);

        assertThrows(IllegalStateException.class, () -> item.reserve(150));

        assertEquals(100, item.getQuantityAvailable());
    }

    @Test
    void release_raisesQuantity() {
        StockItem item = createItem(700, 500);

        item.release(300);

        assertEquals(1000, item.getQuantityAvailable());
    }

    @Test
    void replenish_raisesQuantity() {
        StockItem item = createItem(0, 500);

        item.replenish(2500);

        assertEquals(2500, item.getQuantityAvailable());
    }

    @Test
    void isLow_belowMinimum_returnsTrue() {
        assertTrue(createItem(499, 500).isLow());
    }

    @Test
    void isLow_onMinimum_returnsFalse() {
        assertFalse(createItem(500, 500).isLow());
    }
}
