package com.cadugr.algasensors.temperature_monitoring;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@MockitoBean(types = RabbitAdmin.class)
class TemperatureMonitoringApplicationTests {

	@Test
	void contextLoads() {
	}

}
