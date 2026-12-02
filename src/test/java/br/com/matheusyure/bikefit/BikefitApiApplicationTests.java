package br.com.matheusyure.bikefit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BikefitApiApplicationTests {

	@Test
	void contextLoads() {
	}

}
