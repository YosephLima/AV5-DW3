package com.autobots.microsservicos.comum.erros;

import java.io.IOException;
import java.time.LocalDate;

import javax.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

// Parâmetro de URL com tipo errado (id não numérico, data fora do formato) responde 400 com uma
// mensagem legível, no corpo de erro padrão do Spring Boot
@RestControllerAdvice
public class TratadorErros {
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public void tratar(MethodArgumentTypeMismatchException excecao, HttpServletResponse resposta) throws IOException {
		String formato = LocalDate.class.equals(excecao.getRequiredType()) ? ": use datas no formato aaaa-mm-dd" : "";
		resposta.sendError(HttpStatus.BAD_REQUEST.value(), "Valor inválido para o parâmetro " + excecao.getName() + formato);
	}
}
