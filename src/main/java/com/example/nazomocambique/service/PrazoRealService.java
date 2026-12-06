package com.example.nazomocambique.service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.HistoricoPedidoRepository;

/**
 * Prazo de entrega REAL por estado: média de dias úteis entre a etapa "Enviado" e a etapa "Entregue" dos pedidos
 * da própria loja (lidas do histórico do pedido). Só vale a partir de {@link #MINIMO_ENTREGAS} entregas no
 * estado; antes disso a página continua mostrando a estimativa da {@link PrazoEntregaService}.
 */
@Service
public class PrazoRealService {

	public static final int MINIMO_ENTREGAS = 3;
	private static final Duration VALIDADE = Duration.ofMinutes(10);

	/** Média em dias úteis (uma casa decimal) e quantas entregas entraram na conta. */
	public record PrazoReal(double mediaDias, int entregas) {
	}

	/** Uma mudança de etapa do histórico, já reduzida ao que importa para a conta. */
	record Evento(Long pedidoId, String uf, StatusPedido status, LocalDateTime quando) {
	}

	private final HistoricoPedidoRepository historico;
	private volatile Map<String, PrazoReal> cache = Map.of();
	private volatile Instant validoAte = Instant.EPOCH;

	public PrazoRealService(HistoricoPedidoRepository historico) {
		this.historico = historico;
	}

	/** UF -> prazo real, só dos estados com entregas suficientes. Guardado por 10 minutos. */
	public Map<String, PrazoReal> porEstado() {
		if (Instant.now().isBefore(validoAte)) {
			return cache;
		}
		List<Evento> eventos = historico.eventosDeEntrega().stream()
				.map(l -> new Evento((Long) l[0], (String) l[1], (StatusPedido) l[2], (LocalDateTime) l[3])).toList();
		cache = calcular(eventos);
		validoAte = Instant.now().plus(VALIDADE);
		return cache;
	}

	/** Conta pura (sem banco): eventos em ordem cronológica por pedido. */
	static Map<String, PrazoReal> calcular(List<Evento> eventos) {
		Map<Long, LocalDateTime> envio = new HashMap<>();
		Map<Long, LocalDateTime> entrega = new HashMap<>();
		Map<Long, String> estado = new HashMap<>();
		for (Evento e : eventos) {
			if (e.uf() == null || e.quando() == null) {
				continue;
			}
			estado.put(e.pedidoId(), e.uf().trim().toUpperCase());
			if (e.status() == StatusPedido.ENVIADO) {
				envio.putIfAbsent(e.pedidoId(), e.quando()); // primeiro envio
			} else if (e.status() == StatusPedido.ENTREGUE) {
				entrega.put(e.pedidoId(), e.quando()); // última entrega registrada
			}
		}
		Map<String, long[]> soma = new HashMap<>(); // uf -> {total de dias, entregas}
		for (Map.Entry<Long, LocalDateTime> e : entrega.entrySet()) {
			LocalDateTime saiu = envio.get(e.getKey());
			if (saiu == null || e.getValue().isBefore(saiu)) {
				continue; // pedido sem envio registrado ou datas fora de ordem: não entra na média
			}
			long[] acc = soma.computeIfAbsent(estado.get(e.getKey()), k -> new long[2]);
			acc[0] += diasUteis(saiu.toLocalDate(), e.getValue().toLocalDate());
			acc[1]++;
		}
		Map<String, PrazoReal> resultado = new HashMap<>();
		soma.forEach((uf, acc) -> {
			if (acc[1] >= MINIMO_ENTREGAS) {
				double media = Math.round(acc[0] * 10.0 / acc[1]) / 10.0;
				resultado.put(uf, new PrazoReal(media, (int) acc[1]));
			}
		});
		return Map.copyOf(resultado);
	}

	/** Dias úteis (segunda a sexta) depois de "de" até "ate" inclusive; entregue no mesmo dia do envio conta 1. */
	static int diasUteis(LocalDate de, LocalDate ate) {
		int dias = 0;
		for (LocalDate d = de.plusDays(1); !d.isAfter(ate); d = d.plusDays(1)) {
			if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
				dias++;
			}
		}
		return Math.max(1, dias);
	}
}
