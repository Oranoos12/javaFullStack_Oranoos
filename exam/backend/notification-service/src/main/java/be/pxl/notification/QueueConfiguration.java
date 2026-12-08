package be.pxl.notification;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QueueConfiguration {

    @Bean
    public FanoutExchange orderConfirmedExchange() {
        return new FanoutExchange("order.confirmed");
    }

    @Bean
    public FanoutExchange orderCancelledExchange() {
        return new FanoutExchange("order.cancelled");
    }

    @Bean
    public FanoutExchange deliveryCompletedExchange() {
        return new FanoutExchange("delivery.completed");
    }

    @Bean
    public Queue orderConfirmedQueue() {
        return new Queue("notification.order.confirmed", true);
    }

    @Bean
    public Queue orderCancelledQueue() {
        return new Queue("notification.order.cancelled", true);
    }

    @Bean
    public Queue deliveryCompletedQueue() {
        return new Queue("notification.delivery.completed", true);
    }

    @Bean
    public Binding orderConfirmedBinding() {
        return BindingBuilder.bind(orderConfirmedQueue()).to(orderConfirmedExchange());
    }

    @Bean
    public Binding orderCancelledBinding() {
        return BindingBuilder.bind(orderCancelledQueue()).to(orderCancelledExchange());
    }

    @Bean
    public Binding deliveryCompletedBinding() {
        return BindingBuilder.bind(deliveryCompletedQueue()).to(deliveryCompletedExchange());
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
