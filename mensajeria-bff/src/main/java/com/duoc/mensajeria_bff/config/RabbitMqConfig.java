package com.duoc.mensajeria_bff.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
@EnableRabbit
public class RabbitMqConfig {

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    public ApplicationRunner declareAndVerifyQueues(
            RabbitAdmin rabbitAdmin,
            @Value("${app.rabbitmq.queue}") String queueName,
            @Value("${app.rabbitmq.retry-queue}") String retryQueueName,
            @Value("${app.rabbitmq.dead-letter-queue}") String deadLetterQueueName) {
        return args -> {
            rabbitAdmin.initialize();
            for (String name : new String[]{queueName, retryQueueName, deadLetterQueueName}) {
                if (rabbitAdmin.getQueueProperties(name) == null) {
                    throw new IllegalStateException(
                            "RabbitMQ no declaró la cola configurada: " + name);
                }
            }
        };
    }

    @Bean
    public Queue boletasQueue(@Value("${app.rabbitmq.queue}") String queueName) {
        return new Queue(queueName, true);
    }

    @Bean
    public Queue boletasRetryQueue(
            @Value("${app.rabbitmq.retry-queue}") String retryQueueName,
            @Value("${app.rabbitmq.queue}") String queueName) {
        return new Queue(retryQueueName, true, false, false, Map.of(
                "x-dead-letter-exchange", "",
                "x-dead-letter-routing-key", queueName));
    }

    @Bean
    public Queue boletasDeadLetterQueue(
            @Value("${app.rabbitmq.dead-letter-queue}") String deadLetterQueueName) {
        return new Queue(deadLetterQueueName, true);
    }

    @Bean
    public MessageConverter rabbitMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
