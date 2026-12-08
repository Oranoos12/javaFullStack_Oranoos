package be.pxl.delivery.dto.event;

import java.util.List;

public record DeliveryStartedEvent(Long runId, List<Long> orderIds) {
}
