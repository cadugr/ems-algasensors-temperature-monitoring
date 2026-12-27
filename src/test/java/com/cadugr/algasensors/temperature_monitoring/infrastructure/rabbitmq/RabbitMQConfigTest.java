package com.cadugr.algasensors.temperature_monitoring.infrastructure.rabbitmq;

import com.cadugr.algasensors.temperature_monitoring.api.config.jackson.TSIDJacksonConfig;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.io.IOException;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig
class RabbitMQConfigTest {

    private static final String QUEUE_PROCESS_TEMPERATURE = "temperature-monitoring.process-temperature.v1.q";
    private static final String DEAD_LETTER_QUEUE_PROCESS_TEMPERATURE = "temperature-monitoring.process-temperature.v1.dlq";
    private static final String QUEUE_ALERTING = "temperature-monitoring.alerting.v1.q";
    private static final String EXCHANGE = "temperature-processing.temperature-received.v1.e";

    @Autowired
    private Channel channel;

    @Test
    void shouldDeclareDurableQueueProcessingTemperatureWithDeadLetterOnStartup() throws Exception {
        verify(channel).queueDeclare(QUEUE_PROCESS_TEMPERATURE, true, false, false, Map.of(
                "x-dead-letter-exchange", "",
                "x-dead-letter-routing-key", DEAD_LETTER_QUEUE_PROCESS_TEMPERATURE
        ));
    }

    @Test
    void shouldDeclareDurableDeadLetterQueueProcessingTemperatureOnStartup() throws Exception {
        verify(channel).queueDeclare(DEAD_LETTER_QUEUE_PROCESS_TEMPERATURE, true, false, false, Map.of());
    }

    @Test
    void shouldBindQueueProcessingTemperatureToTemperatureReceivedExchangeOnStartup() throws Exception {
        verify(channel).queueBind(QUEUE_PROCESS_TEMPERATURE, EXCHANGE, "", Map.of());
    }

    @Test
    void shouldDeclareDurableQueueAlertingOnStartup() throws Exception {
        verify(channel).queueDeclare(QUEUE_ALERTING, true, false, false, Map.of());
    }

    @Test
    void shouldBindQueueAlertingToTemperatureReceivedExchangeOnStartup() throws Exception {
        verify(channel).queueBind(QUEUE_ALERTING, EXCHANGE, "", Map.of());
    }

    @Configuration
    @ImportAutoConfiguration(JacksonAutoConfiguration.class)
    @Import({RabbitMQConfig.class, RabbitMQInitializer.class, TSIDJacksonConfig.class})
    static class TestConfig {

        @Bean
        Channel channel() throws IOException {
            Channel channel = mock(Channel.class);
            when(channel.queueDeclare(anyString(), anyBoolean(), anyBoolean(), anyBoolean(), any()))
                    .thenReturn(mock(AMQP.Queue.DeclareOk.class));
            return channel;
        }

        @Bean
        ConnectionFactory connectionFactory(Channel channel) {
            Connection connection = mock(Connection.class);
            when(connection.createChannel(anyBoolean())).thenReturn(channel);

            ConnectionFactory connectionFactory = mock(ConnectionFactory.class);
            when(connectionFactory.createConnection()).thenReturn(connection);
            return connectionFactory;
        }
    }
}
