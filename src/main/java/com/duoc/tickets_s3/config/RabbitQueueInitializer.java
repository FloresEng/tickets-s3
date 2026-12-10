package com.duoc.tickets_s3.config;

import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class RabbitQueueInitializer implements ApplicationRunner {

    private final RabbitAdmin rabbitAdmin;

    public RabbitQueueInitializer(RabbitAdmin rabbitAdmin) {
        this.rabbitAdmin = rabbitAdmin;
    }

    @Override
    public void run(ApplicationArguments args) {
        rabbitAdmin.initialize();
    }
}
