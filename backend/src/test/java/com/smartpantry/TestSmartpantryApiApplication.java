package com.smartpantry;

import org.springframework.boot.SpringApplication;

public class TestSmartpantryApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(SmartpantryApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
