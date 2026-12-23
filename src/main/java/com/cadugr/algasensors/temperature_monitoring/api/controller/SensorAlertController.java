package com.cadugr.algasensors.temperature_monitoring.api.controller;

import com.cadugr.algasensors.temperature_monitoring.api.model.SensorAlertInput;
import com.cadugr.algasensors.temperature_monitoring.api.model.SensorAlertOutput;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorAlert;
import com.cadugr.algasensors.temperature_monitoring.domain.model.SensorId;
import com.cadugr.algasensors.temperature_monitoring.domain.repository.SensorAlertRepository;
import io.hypersistence.tsid.TSID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sensors/{sensorId}/alert")
@RequiredArgsConstructor
public class SensorAlertController {

    private final SensorAlertRepository sensorAlertRepository;

    @GetMapping
    public SensorAlertOutput getDetail(@PathVariable TSID sensorId) {
        return toOutput(findByIdOrFail(sensorId));
    }

    @PutMapping
    public SensorAlertOutput createOrUpdate(@PathVariable TSID sensorId,
                                            @RequestBody SensorAlertInput input) {
        SensorAlert sensorAlert = SensorAlert.builder()
                .id(new SensorId(sensorId))
                .maxTemperature(input.getMaxTemperature())
                .minTemperature(input.getMinTemperature())
                .build();

        return toOutput(sensorAlertRepository.saveAndFlush(sensorAlert));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable TSID sensorId) {
        sensorAlertRepository.delete(findByIdOrFail(sensorId));
    }

    private SensorAlert findByIdOrFail(TSID sensorId) {
        return sensorAlertRepository.findById(new SensorId(sensorId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private SensorAlertOutput toOutput(SensorAlert sensorAlert) {
        return SensorAlertOutput.builder()
                .id(sensorAlert.getId().getValue())
                .maxTemperature(sensorAlert.getMaxTemperature())
                .minTemperature(sensorAlert.getMinTemperature())
                .build();
    }
}
