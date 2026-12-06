package com.autobots.microsservicos.catalogo.modelos;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class Catalogo extends RepresentationModel<Catalogo> {
	private final Long empresaId;
	private final List<Mercadoria> mercadorias;
	private final List<Servico> servicos;
}
