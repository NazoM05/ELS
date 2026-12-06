package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.util.List;

import com.example.nazomocambique.model.Pacote;

/** Cotação de frete de várias transportadoras. Interface para os testes não precisarem de rede. */
public interface CotacaoMelhorEnvio {

	/** Um serviço de uma transportadora (ex.: Correios / PAC). valor e prazo já são os da conta da loja. */
	record ServicoEnvio(int id, String nome, String empresa, BigDecimal valor, int prazoDias) {
	}

	/** True quando o token está nas variáveis de ambiente. */
	boolean configurado();

	/** @throws MelhorEnvioIndisponivelException quando a API falha ou recusa */
	List<ServicoEnvio> cotar(String ambiente, String cepOrigem, String cepDestino, Pacote pacote, BigDecimal valorSegurado);
}
