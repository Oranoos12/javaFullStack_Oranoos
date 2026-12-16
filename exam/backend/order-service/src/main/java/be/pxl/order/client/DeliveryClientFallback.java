package be.pxl.order.client;

import be.pxl.order.dto.client.SlotAvailabilityResponse;
import be.pxl.order.exception.ServiceUnavailableException;
import be.pxl.order.exception.SlotNotFoundException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DeliveryClientFallback implements DeliveryClient {

    private static final Logger log = LoggerFactory.getLogger(DeliveryClientFallback.class);

    private final Throwable cause;

    public DeliveryClientFallback(Throwable cause) {
        this.cause = cause;
    }

    @Override
    public SlotAvailabilityResponse checkSlot(Long slotId) {
        if (isNotFound(cause)) {
            throw new SlotNotFoundException(slotId);
        }
        log.warn("delivery-service onbereikbaar, bestelling wordt geweigerd");
        throw new ServiceUnavailableException("delivery-service");
    }

    private boolean isNotFound(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof FeignException.NotFound) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
