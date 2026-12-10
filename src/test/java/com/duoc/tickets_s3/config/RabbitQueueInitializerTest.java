package com.duoc.tickets_s3.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.ApplicationArguments;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RabbitQueueInitializerTest {

    @Test
    void declaresQueuesWhenTheApplicationStarts() {
        RabbitAdmin rabbitAdmin = mock(RabbitAdmin.class);

        new RabbitQueueInitializer(rabbitAdmin).run(mock(ApplicationArguments.class));

        verify(rabbitAdmin).initialize();
    }
}
