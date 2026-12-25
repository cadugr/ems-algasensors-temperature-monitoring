package com.cadugr.algasensors.temperature_monitoring.domain.service;

import com.cadugr.algasensors.temperature_monitoring.api.model.TemperatureLogData;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorId;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorMonitoring;
import com.cadugr.algasensors.temperature_monitoring.domain.model.TemperatureLog;
import com.cadugr.algasensors.temperature_monitoring.domain.model.TemperatureLogId;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.SensorMonitoringRepository;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.TemperatureLogRepository;
import io.hypersistence.tsid.TSID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemperatureMonitoringServiceTest {

    private static final TSID SENSOR_TSID = TSID.from("0SMA7Z97FMWMZ");
    private static final SensorId SENSOR_ID = new SensorId(SENSOR_TSID);
    private static final UUID LOG_ID = UUID.fromString("0193f000-0000-7000-8000-000000000001");
    private static final OffsetDateTime REGISTERED_AT = OffsetDateTime.parse("2026-01-15T10:30:00Z");
    private static final Double PREVIOUS_TEMPERATURE = 20.0;
    private static final Double NEW_TEMPERATURE = 23.5;

    @Mock
    private SensorMonitoringRepository sensorMonitoringRepository;

    @Mock
    private TemperatureLogRepository temperatureLogRepository;

    @InjectMocks
    private TemperatureMonitoringService service;

    @Test
    void shouldUpdateMonitoringAndSaveLogWhenEnabled() {
        SensorMonitoring monitoring = monitoring(true);
        when(sensorMonitoringRepository.findById(SENSOR_ID)).thenReturn(Optional.of(monitoring));

        service.processTemperatureReading(reading());

        assertThat(monitoring.getLastTemperature()).isEqualTo(NEW_TEMPERATURE);
        assertThat(monitoring.getUpdatedAt()).isAfter(REGISTERED_AT);
        verify(sensorMonitoringRepository).save(monitoring);
        verify(temperatureLogRepository).save(TemperatureLog.builder()
                .id(new TemperatureLogId(LOG_ID))
                .sensorId(SENSOR_ID)
                .registeredAt(REGISTERED_AT)
                .value(NEW_TEMPERATURE)
                .build());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = false)
    void shouldIgnoreReadingWhenMonitoringIsNotEnabled(Boolean enabled) {
        SensorMonitoring monitoring = monitoring(enabled);
        when(sensorMonitoringRepository.findById(SENSOR_ID)).thenReturn(Optional.of(monitoring));

        service.processTemperatureReading(reading());

        assertThat(monitoring).isEqualTo(monitoring(enabled));
        verify(sensorMonitoringRepository, never()).save(any());
        verifyNoInteractions(temperatureLogRepository);
    }

    @Test
    void shouldIgnoreReadingWhenSensorHasNoMonitoring() {
        when(sensorMonitoringRepository.findById(SENSOR_ID)).thenReturn(Optional.empty());

        service.processTemperatureReading(reading());

        verify(sensorMonitoringRepository, never()).save(any());
        verifyNoInteractions(temperatureLogRepository);
    }

    private static SensorMonitoring monitoring(Boolean enabled) {
        return SensorMonitoring.builder()
                .id(SENSOR_ID)
                .enabled(enabled)
                .lastTemperature(PREVIOUS_TEMPERATURE)
                .updatedAt(REGISTERED_AT)
                .build();
    }

    private static TemperatureLogData reading() {
        return TemperatureLogData.builder()
                .id(LOG_ID)
                .sensorId(SENSOR_TSID)
                .registeredAt(REGISTERED_AT)
                .value(NEW_TEMPERATURE)
                .build();
    }
}
