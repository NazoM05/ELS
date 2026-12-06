package com.example.nazomocambique.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Confere a cada 2 minutos as notas ainda "em andamento" no provedor fiscal (intervalo: fiscal.sincronizacao-intervalo-ms). */
@Component
public class SincronizacaoNotasFiscaisJob {

	private final NotaFiscalService notaFiscalService;

	public SincronizacaoNotasFiscaisJob(NotaFiscalService notaFiscalService) {
		this.notaFiscalService = notaFiscalService;
	}

	@Scheduled(initialDelay = 90_000, fixedDelayString = "${fiscal.sincronizacao-intervalo-ms:120000}")
	public void sincronizar() {
		notaFiscalService.sincronizarPendentes();
	}
}
