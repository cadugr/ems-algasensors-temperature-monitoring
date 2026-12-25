package com.cadugr.algasensors.temperature_monitoring.api.controller;

import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorId;
import com.cadugr.algasensors.temperature_monitoring.domain.model.TemperatureLog;
import com.cadugr.algasensors.temperature_monitoring.domain.model.TemperatureLogId;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.TemperatureLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:temperature-log-test;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@AutoConfigureMockMvc
@MockitoBean(types = RabbitAdmin.class)
class TemperatureLogControllerTest {

    private static final String TEMPERATURES_URL = "/api/sensors/{sensorId}/temperatures";
    private static final SensorId SENSOR_ID = new SensorId("0SMA7Z97FMWMZ");
    private static final SensorId OTHER_SENSOR_ID = new SensorId("0SMA7Z97FMWN0");
    private static final OffsetDateTime REGISTERED_AT = OffsetDateTime.parse("2026-01-15T10:30:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TemperatureLogRepository temperatureLogRepository;

    @BeforeEach
    void setUp() {
        temperatureLogRepository.deleteAll();
    }

    @Test
    void shouldReturnOnlyLogsOfRequestedSensor() throws Exception {
        TemperatureLog temperatureLog = saveLog(SENSOR_ID, 23.5, REGISTERED_AT);
        saveLog(OTHER_SENSOR_ID, 99.0, REGISTERED_AT);

        mockMvc.perform(get(TEMPERATURES_URL, SENSOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(temperatureLog.getId().toString()))
                .andExpect(jsonPath("$.content[0].sensorId").value(SENSOR_ID.toString()))
                .andExpect(jsonPath("$.content[0].value").value(23.5))
                .andExpect(jsonPath("$.content[0].registeredAt").value(notNullValue()));
    }

    @Test
    void shouldReturnEmptyPageWhenSensorHasNoLogs() throws Exception {
        mockMvc.perform(get(TEMPERATURES_URL, SENSOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value(empty()))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void shouldReturnMostRecentLogsFirstByDefault() throws Exception {
        saveLogsOutOfOrder();

        mockMvc.perform(get(TEMPERATURES_URL, SENSOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].value").value(contains(23.0, 22.0, 21.0)));
    }

    @Test
    void shouldRespectRequestedSort() throws Exception {
        saveLogsOutOfOrder();

        mockMvc.perform(get(TEMPERATURES_URL, SENSOR_ID).param("sort", "registeredAt,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].value").value(contains(21.0, 22.0, 23.0)));
    }

    @Test
    void shouldPaginateLogs() throws Exception {
        saveLogsOutOfOrder();

        mockMvc.perform(get(TEMPERATURES_URL, SENSOR_ID).param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].value").value(contains(21.0)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void shouldRejectInvalidSensorId() throws Exception {
        mockMvc.perform(get(TEMPERATURES_URL, "xyz"))
                .andExpect(status().isBadRequest());
    }

    private void saveLogsOutOfOrder() {
        saveLog(SENSOR_ID, 22.0, REGISTERED_AT.plusMinutes(1));
        saveLog(SENSOR_ID, 23.0, REGISTERED_AT.plusMinutes(2));
        saveLog(SENSOR_ID, 21.0, REGISTERED_AT);
    }

    private TemperatureLog saveLog(SensorId sensorId, Double value, OffsetDateTime registeredAt) {
        return temperatureLogRepository.saveAndFlush(TemperatureLog.builder()
                .id(new TemperatureLogId(UUID.randomUUID()))
                .sensorId(sensorId)
                .value(value)
                .registeredAt(registeredAt)
                .build());
    }
}
