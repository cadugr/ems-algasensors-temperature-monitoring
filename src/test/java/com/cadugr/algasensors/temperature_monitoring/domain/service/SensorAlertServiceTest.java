package com.cadugr.algasensors.temperature_monitoring.domain.service;

import com.cadugr.algasensors.temperature_monitoring.api.model.TemperatureLogData;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorAlert;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorId;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.SensorAlertRepository;
import io.hypersistence.tsid.TSID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SensorAlertServiceTest {

    private static final TSID SENSOR_TSID = TSID.from("0SMA7Z97FMWMZ");
    private static final SensorId SENSOR_ID = new SensorId(SENSOR_TSID);

    @Mock
    private SensorAlertRepository sensorAlertRepository;

    @InjectMocks
    private SensorAlertService service;

    @ParameterizedTest(name = "min={0}, max={1}, temperatura={2}: {3}")
    @CsvSource({
            "10, 30, 30.1, Alert Max Temp",
            "10, 30, 30,   Alert Max Temp",
            "10, 30, 29.9, Alert Ignored",
            "10, 30, 10.1, Alert Ignored",
            "10, 30, 10,   Alert Min Temp",
            "10, 30, 9.9,  Alert Min Temp",
            "  , 30, 30,   Alert Max Temp",
            "  , 30, -50,  Alert Ignored",
            "10,   , 10,   Alert Min Temp",
            "10,   , 90,   Alert Ignored",
            "  ,   , 20,   Alert Ignored"
    })
    void shouldCompareTemperatureWithLimits(Double min, Double max, Double temperature, String expected,
                                            CapturedOutput output) {
        when(sensorAlertRepository.findById(SENSOR_ID)).thenReturn(Optional.of(SensorAlert.builder()
                .id(SENSOR_ID)
                .minTemperature(min)
                .maxTemperature(max)
                .build()));

        service.handleAlert(reading(temperature));

        assertOnlyLogged(output, expected, temperature);
    }

    @Test
    void shouldIgnoreAlertWhenSensorHasNoLimits(CapturedOutput output) {
        when(sensorAlertRepository.findById(SENSOR_ID)).thenReturn(Optional.empty());

        service.handleAlert(reading(99.0));

        assertOnlyLogged(output, "Alert Ignored", 99.0);
    }

    private static void assertOnlyLogged(CapturedOutput output, String expected, Double temperature) {
        assertThat(output).containsOnlyOnce("Alert ")
                .contains(expected + ": SensorId " + SENSOR_TSID + " Temp " + temperature);
    }

    private static TemperatureLogData reading(Double temperature) {
        return TemperatureLogData.builder()
                .id(UUID.fromString("0193f000-0000-7000-8000-000000000001"))
                .sensorId(SENSOR_TSID)
                .registeredAt(OffsetDateTime.parse("2026-01-15T10:30:00Z"))
                .value(temperature)
                .build();
    }
}
