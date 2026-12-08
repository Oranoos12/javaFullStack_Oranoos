package be.pxl.inventory;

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
    public FanoutExchange ingredientCreatedExchange() {
        return new FanoutExchange("ingredient.created");
    }

    @Bean
    public FanoutExchange orderConfirmedExchange() {
        return new FanoutExchange("order.confirmed");
    }

    @Bean
    public FanoutExchange orderCancelledExchange() {
        return new FanoutExchange("order.cancelled");
    }

    @Bean
    public Queue ingredientCreatedQueue() {
        return new Queue("inventory.ingredient.created", true);
    }

    @Bean
    public Queue orderConfirmedQueue() {
        return new Queue("inventory.order.confirmed", true);
    }

    @Bean
    public Queue orderCancelledQueue() {
        return new Queue("inventory.order.cancelled", true);
    }

    @Bean
    public Binding ingredientCreatedBinding() {
        return BindingBuilder.bind(ingredientCreatedQueue()).to(ingredientCreatedExchange());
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
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}