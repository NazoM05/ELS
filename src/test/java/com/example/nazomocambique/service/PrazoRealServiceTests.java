package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.service.PrazoRealService.Evento;
import com.example.nazomocambique.service.PrazoRealService.PrazoReal;

class PrazoRealServiceTests {

	// 2026-12-07 é segunda-feira
	private static final LocalDateTime SEGUNDA = LocalDateTime.of(2026, 12, 7, 10, 0);

	private static void entrega(List<Evento> lista, long id, String uf, LocalDateTime envio, int diasCorridos) {
		lista.add(new Evento(id, uf, StatusPedido.ENVIADO, envio));
		lista.add(new Evento(id, uf, StatusPedido.ENTREGUE, envio.plusDays(diasCorridos)));
	}

	@Test
	void diasUteisIgnoraFimDeSemana() {
		assertEquals(4, PrazoRealService.diasUteis(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 11)));
		// sexta -> terça seguinte: segunda e terça
		assertEquals(2, PrazoRealService.diasUteis(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 8)));
		// mesmo dia conta 1
		assertEquals(1, PrazoRealService.diasUteis(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 7)));
	}

	@Test
	void mediaPorEstadoSoApareceComEntregasSuficientes() {
		List<Evento> e = new ArrayList<>();
		entrega(e, 1, "RS", SEGUNDA, 2); // 2 úteis
		entrega(e, 2, "RS", SEGUNDA, 4); // 4 úteis
		entrega(e, 3, "RS", SEGUNDA, 3); // 3 úteis
		entrega(e, 4, "AM", SEGUNDA, 9); // só uma entrega no AM
		Map<String, PrazoReal> r = PrazoRealService.calcular(e);
		assertEquals(3.0, r.get("RS").mediaDias());
		assertEquals(3, r.get("RS").entregas());
		assertFalse(r.containsKey("AM"));
	}

	@Test
	void pedidoSemEnvioOuComDatasInvertidasNaoEntraNaMedia() {
		List<Evento> e = new ArrayList<>();
		entrega(e, 1, "SP", SEGUNDA, 1);
		entrega(e, 2, "SP", SEGUNDA, 1);
		entrega(e, 3, "SP", SEGUNDA, 1);
		e.add(new Evento(4L, "SP", StatusPedido.ENTREGUE, SEGUNDA)); // sem envio registrado
		e.add(new Evento(5L, "SP", StatusPedido.ENVIADO, SEGUNDA.plusDays(3)));
		e.add(new Evento(5L, "SP", StatusPedido.ENTREGUE, SEGUNDA)); // entregue antes de enviar
		PrazoReal sp = PrazoRealService.calcular(e).get("SP");
		assertEquals(3, sp.entregas());
		assertEquals(1.0, sp.mediaDias());
		assertTrue(PrazoRealService.calcular(List.of()).isEmpty());
	}

	@Test
	void usaOPrimeiroEnvioEArredondaUmaCasa() {
		List<Evento> e = new ArrayList<>();
		entrega(e, 1, "pr", SEGUNDA, 1);
		entrega(e, 2, "PR", SEGUNDA, 1);
		entrega(e, 3, "PR", SEGUNDA, 2);
		e.add(new Evento(3L, "PR", StatusPedido.ENVIADO, SEGUNDA.plusDays(1))); // reenvio não vale
		PrazoReal pr = PrazoRealService.calcular(e).get("PR");
		assertEquals(1.3, pr.mediaDias()); // (1 + 1 + 2) / 3
	}
}
