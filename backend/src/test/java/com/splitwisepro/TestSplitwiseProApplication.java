package com.splitwisepro;

import org.springframework.boot.SpringApplication;

public class TestSplitwiseProApplication {

	public static void main(String[] args) {
		SpringApplication.from(SplitwiseProApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
