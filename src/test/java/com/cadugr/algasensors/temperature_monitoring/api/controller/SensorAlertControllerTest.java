package com.cadugr.algasensors.temperature_monitoring.api.controller;

import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorAlert;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorId;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.SensorAlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:sensor-alert-test;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@AutoConfigureMockMvc
@MockitoBean(types = RabbitAdmin.class)
class SensorAlertControllerTest {

    private static final String ALERT_URL = "/api/sensors/{sensorId}/alert";
    private static final SensorId SENSOR_ID = new SensorId("0SMA7Z97FMWMZ");
    private static final SensorId OTHER_SENSOR_ID = new SensorId("0SMA7Z97FMWN0");
    private static final String INPUT = """
            {"maxTemperature": 30.5, "minTemperature": -5.0}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SensorAlertRepository sensorAlertRepository;

    @BeforeEach
    void setUp() {
        sensorAlertRepository.deleteAll();
    }

    @Test
    void shouldReturnStoredAlert() throws Exception {
        saveAlert(SENSOR_ID);

        mockMvc.perform(get(ALERT_URL, SENSOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SENSOR_ID.toString()))
                .andExpect(jsonPath("$.maxTemperature").value(20.0))
                .andExpect(jsonPath("$.minTemperature").value(10.0));
    }

    @Test
    void shouldReturnNotFoundWhenAlertDoesNotExist() throws Exception {
        saveAlert(OTHER_SENSOR_ID);

        mockMvc.perform(get(ALERT_URL, SENSOR_ID)).andExpect(status().isNotFound());
        mockMvc.perform(delete(ALERT_URL, SENSOR_ID)).andExpect(status().isNotFound());

        assertThat(sensorAlertRepository.existsById(OTHER_SENSOR_ID)).isTrue();
    }

    @Test
    void shouldCreateAlertWhenItDoesNotExist() throws Exception {
        putAlert(INPUT);

        assertStoredAlert(30.5, -5.0);
    }

    @Test
    void shouldUpdateExistingAlert() throws Exception {
        saveAlert(SENSOR_ID);

        putAlert(INPUT);

        assertThat(sensorAlertRepository.count()).isEqualTo(1);
        assertStoredAlert(30.5, -5.0);
    }

    @Test
    void shouldAcceptNullTemperatures() throws Exception {
        saveAlert(SENSOR_ID);

        mockMvc.perform(put(ALERT_URL, SENSOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"maxTemperature": null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxTemperature").value(nullValue()))
                .andExpect(jsonPath("$.minTemperature").value(nullValue()));

        assertStoredAlert(null, null);
    }

    @Test
    void shouldDeleteOnlyRequestedAlert() throws Exception {
        saveAlert(SENSOR_ID);
        saveAlert(OTHER_SENSOR_ID);

        mockMvc.perform(delete(ALERT_URL, SENSOR_ID))
                .andExpect(status().isNoContent());

        assertThat(sensorAlertRepository.existsById(SENSOR_ID)).isFalse();
        assertThat(sensorAlertRepository.existsById(OTHER_SENSOR_ID)).isTrue();
    }

    @Test
    void shouldRejectInvalidSensorId() throws Exception {
        mockMvc.perform(get(ALERT_URL, "xyz")).andExpect(status().isBadRequest());
        mockMvc.perform(delete(ALERT_URL, "xyz")).andExpect(status().isBadRequest());
        mockMvc.perform(put(ALERT_URL, "xyz")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INPUT))
                .andExpect(status().isBadRequest());
    }

    private void putAlert(String input) throws Exception {
        mockMvc.perform(put(ALERT_URL, SENSOR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(input))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SENSOR_ID.toString()))
                .andExpect(jsonPath("$.maxTemperature").value(30.5))
                .andExpect(jsonPath("$.minTemperature").value(-5.0));
    }

    private void saveAlert(SensorId sensorId) {
        sensorAlertRepository.saveAndFlush(SensorAlert.builder()
                .id(sensorId)
                .maxTemperature(20.0)
                .minTemperature(10.0)
                .build());
    }

    private void assertStoredAlert(Double maxTemperature, Double minTemperature) {
        SensorAlert sensorAlert = sensorAlertRepository.findById(SENSOR_ID).orElseThrow();
        assertThat(sensorAlert.getMaxTemperature()).isEqualTo(maxTemperature);
        assertThat(sensorAlert.getMinTemperature()).isEqualTo(minTemperature);
    }
}
