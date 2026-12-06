package com.autobots.microsservicos.vendas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// O scan inclui com.autobots.microsservicos.comum: segurança, cliente HTTP e tratamento de erros
@SpringBootApplication(scanBasePackages = "com.autobots.microsservicos")
public class VendasApplication {
	public static void main(String[] args) {
		SpringApplication.run(VendasApplication.class, args);
	}
}
