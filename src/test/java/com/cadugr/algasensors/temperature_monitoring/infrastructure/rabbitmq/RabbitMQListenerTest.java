package com.cadugr.algasensors.temperature_monitoring.infrastructure.rabbitmq;

import com.cadugr.algasensors.temperature_monitoring.api.model.TemperatureLogData;
import com.cadugr.algasensors.temperature_monitoring.domain.service.TemperatureMonitoringService;
import com.rabbitmq.client.Channel;
import io.hypersistence.tsid.TSID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@SpringBootTest
@MockitoBean(types = RabbitAdmin.class)
class RabbitMQListenerTest {

    private static final String QUEUE = "temperature-monitoring.process-temperature.v1.q";
    private static final String SENSOR_ID = "0SMA7Z97FMWMZ";

    @Autowired
    private RabbitListenerEndpointRegistry registry;

    @MockitoBean
    private TemperatureMonitoringService temperatureMonitoringService;

    @Test
    void shouldProcessTemperatureMessageFromQueue() throws Exception {
        // Mesmo formato publicado pelo temperature-processing, incluindo o __TypeId__ de uma classe que não existe aqui
        Message message = MessageBuilder.withBody("""
                        {
                          "id": "0193f000-0000-7000-8000-000000000001",
                          "sensorId": "0SMA7Z97FMWMZ",
                          "registeredAt": "2026-01-15T10:30:00Z",
                          "value": 23.5
                        }
                        """.getBytes(StandardCharsets.UTF_8))
                .setContentType("application/json")
                .setHeader("sensorId", SENSOR_ID)
                .setHeader("__TypeId__", "com.cadugr.algasensors.temperature.processing.api.model.TemperatureLogOutput")
                .build();

        deliver(message);

        ArgumentCaptor<TemperatureLogData> data = ArgumentCaptor.forClass(TemperatureLogData.class);
        verify(temperatureMonitoringService).processTemperatureReading(data.capture());

        assertThat(data.getValue().getId()).isEqualTo(UUID.fromString("0193f000-0000-7000-8000-000000000001"));
        assertThat(data.getValue().getSensorId()).isEqualTo(TSID.from(SENSOR_ID));
        assertThat(data.getValue().getRegisteredAt()).isEqualTo(OffsetDateTime.parse("2026-01-15T10:30:00Z"));
        assertThat(data.getValue().getValue()).isEqualTo(23.5);
    }

    private void deliver(Message message) throws Exception {
        assertThat(registry.getListenerContainers()).hasSize(1);
        AbstractMessageListenerContainer container =
                (AbstractMessageListenerContainer) registry.getListenerContainers().iterator().next();
        assertThat(container.getQueueNames()).containsExactly(QUEUE);
        assertThat(container.isRunning()).isFalse();

        ((ChannelAwareMessageListener) container.getMessageListener()).onMessage(message, mock(Channel.class));
    }
}
