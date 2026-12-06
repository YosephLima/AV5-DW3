package com.autobots.microsservicos.funcionarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// O scan inclui com.autobots.microsservicos.comum: segurança, cliente HTTP e tratamento de erros
@SpringBootApplication(scanBasePackages = "com.autobots.microsservicos")
public class FuncionariosApplication {
	public static void main(String[] args) {
		SpringApplication.run(FuncionariosApplication.class, args);
	}
}
