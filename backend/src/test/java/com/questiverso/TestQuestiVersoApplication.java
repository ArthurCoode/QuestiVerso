package com.questiverso;

import org.springframework.boot.SpringApplication;

public class TestQuestiVersoApplication {

	public static void main(String[] args) {
		SpringApplication.from(QuestiVersoApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
