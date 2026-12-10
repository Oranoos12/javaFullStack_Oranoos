package be.pxl.delivery;

import be.pxl.delivery.model.DeliverySlot;
import be.pxl.delivery.repository.DeliverySlotRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataSeederTest {

    @Mock
    private DeliverySlotRepository slotRepository;

    @InjectMocks
    private DataSeeder dataSeeder;

    @Test
    void run_emptyDatabase_createsThreeSlotsForFourDays() {
        when(slotRepository.count()).thenReturn(0L);

        dataSeeder.run();

        ArgumentCaptor<DeliverySlot> captor = ArgumentCaptor.forClass(DeliverySlot.class);
        verify(slotRepository, times(12)).save(captor.capture());
        List<DeliverySlot> slots = captor.getAllValues();
        assertEquals(LocalDate.now().plusDays(1), slots.get(0).getDate());
        assertEquals(LocalDate.now().plusDays(4), slots.get(11).getDate());
        assertEquals(2, slots.get(2).getCapacity());
    }

    @Test
    void run_slotsAlreadyPresent_createsNothing() {
        when(slotRepository.count()).thenReturn(5L);

        dataSeeder.run();

        verify(slotRepository, never()).save(any());
    }
}
