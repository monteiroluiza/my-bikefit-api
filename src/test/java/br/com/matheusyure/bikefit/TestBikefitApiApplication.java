package br.com.matheusyure.bikefit;

import org.springframework.boot.SpringApplication;

public class TestBikefitApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(BikefitApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
