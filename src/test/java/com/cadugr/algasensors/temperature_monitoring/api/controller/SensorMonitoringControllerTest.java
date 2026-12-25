package com.cadugr.algasensors.temperature_monitoring.api.controller;

import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorId;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorMonitoring;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.SensorMonitoringRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:sensor-monitoring-test;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@AutoConfigureMockMvc
@MockitoBean(types = RabbitAdmin.class)
class SensorMonitoringControllerTest {

    private static final String MONITORING_URL = "/api/sensors/{sensorId}/monitoring";
    private static final String ENABLE_URL = MONITORING_URL + "/enable";
    private static final SensorId SENSOR_ID = new SensorId("0SMA7Z97FMWMZ");
    private static final OffsetDateTime UPDATED_AT = OffsetDateTime.parse("2026-01-15T10:30:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SensorMonitoringRepository sensorMonitoringRepository;

    @BeforeEach
    void setUp() {
        sensorMonitoringRepository.deleteAll();
    }

    @Test
    void shouldReturnDisabledMonitoringWhenSensorHasNoRecord() throws Exception {
        mockMvc.perform(get(MONITORING_URL, SENSOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SENSOR_ID.toString()))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.lastTemperature").value(nullValue()))
                .andExpect(jsonPath("$.updatedAt").value(nullValue()));

        assertThat(sensorMonitoringRepository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnStoredMonitoring() throws Exception {
        saveMonitoring(true);

        mockMvc.perform(get(MONITORING_URL, SENSOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SENSOR_ID.toString()))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.lastTemperature").value(23.5))
                .andExpect(jsonPath("$.updatedAt").value(notNullValue()));
    }

    @Test
    void shouldCreateEnabledMonitoringWhenSensorHasNoRecord() throws Exception {
        mockMvc.perform(put(ENABLE_URL, SENSOR_ID))
                .andExpect(status().isNoContent());

        assertThat(findMonitoring().getEnabled()).isTrue();
    }

    @Test
    void shouldEnableMonitoringKeepingLastReading() throws Exception {
        saveMonitoring(false);

        mockMvc.perform(put(ENABLE_URL, SENSOR_ID))
                .andExpect(status().isNoContent());

        assertThat(findMonitoring().getEnabled()).isTrue();
        assertLastReadingIsKept();
    }

    @Test
    void shouldRejectEnablingWhenMonitoringIsAlreadyEnabled() throws Exception {
        saveMonitoring(true);

        mockMvc.perform(put(ENABLE_URL, SENSOR_ID))
                .andExpect(status().isUnprocessableEntity());

        assertThat(findMonitoring().getEnabled()).isTrue();
        assertLastReadingIsKept();
    }

    @Test
    void shouldDisableMonitoringKeepingLastReading() throws Exception {
        saveMonitoring(true);

        mockMvc.perform(delete(ENABLE_URL, SENSOR_ID))
                .andExpect(status().isNoContent());

        assertThat(findMonitoring().getEnabled()).isFalse();
        assertLastReadingIsKept();
    }

    @Test
    void shouldRejectInvalidSensorId() throws Exception {
        mockMvc.perform(get(MONITORING_URL, "xyz")).andExpect(status().isBadRequest());
        mockMvc.perform(put(ENABLE_URL, "xyz")).andExpect(status().isBadRequest());
        mockMvc.perform(delete(ENABLE_URL, "xyz")).andExpect(status().isBadRequest());
    }

    private void saveMonitoring(boolean enabled) {
        sensorMonitoringRepository.saveAndFlush(SensorMonitoring.builder()
                .id(SENSOR_ID)
                .enabled(enabled)
                .lastTemperature(23.5)
                .updatedAt(UPDATED_AT)
                .build());
    }

    private SensorMonitoring findMonitoring() {
        return sensorMonitoringRepository.findById(SENSOR_ID).orElseThrow();
    }

    private void assertLastReadingIsKept() {
        SensorMonitoring sensorMonitoring = findMonitoring();
        assertThat(sensorMonitoring.getLastTemperature()).isEqualTo(23.5);
        assertThat(sensorMonitoring.getUpdatedAt()).isEqualTo(UPDATED_AT);
    }
}
