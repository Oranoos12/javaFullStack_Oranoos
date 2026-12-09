package be.pxl.notification;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@SpringBootTest
@ActiveProfiles("test")
class QueueConfigurationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void declaresOwnQueuePerEvent() {
        Map<String, Queue> queues = context.getBeansOfType(Queue.class);

        assertEquals(3, queues.size());
        assertEquals("notification.order.confirmed", context.getBean("orderConfirmedQueue", Queue.class).getName());
        assertEquals("notification.order.cancelled", context.getBean("orderCancelledQueue", Queue.class).getName());
        assertEquals("notification.delivery.completed", context.getBean("deliveryCompletedQueue", Queue.class).getName());
    }

    @Test
    void bindsQueuesToFanoutExchanges() {
        assertEquals("order.confirmed", context.getBean("orderConfirmedExchange", FanoutExchange.class).getName());
        Binding binding = context.getBean("orderConfirmedBinding", Binding.class);

        assertEquals("order.confirmed", binding.getExchange());
        assertEquals("notification.order.confirmed", binding.getDestination());
        assertEquals(3, context.getBeansOfType(Binding.class).size());
    }

    @Test
    void usesJsonMessageConverter() {
        assertInstanceOf(JacksonJsonMessageConverter.class, context.getBean("messageConverter"));
    }
}
