package com.example.nazomocambique.securityconfig;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de tentativas por chave (normalmente o IP) numa janela deslizante, em memória.
 * Serve de freio simples contra força bruta; com várias instâncias do app cada uma conta a sua parte
 * (o limite por conta/código da recuperação de senha continua valendo no banco).
 */
public class LimitadorTentativas {

	private static final int LIMPEZA_ACIMA_DE = 10_000;

	private final int maximo;
	private final long janelaMs;
	private final Clock relogio;
	private final ConcurrentHashMap<String, Deque<Long>> registros = new ConcurrentHashMap<>();

	public LimitadorTentativas(int maximo, Duration janela) {
		this(maximo, janela, Clock.systemUTC());
	}

	LimitadorTentativas(int maximo, Duration janela, Clock relogio) {
		this.maximo = maximo;
		this.janelaMs = janela.toMillis();
		this.relogio = relogio;
	}

	/** Já gastou todas as tentativas da janela? Não conta nada. */
	public boolean bloqueado(String chave) {
		Deque<Long> fila = registros.get(chave);
		if (fila == null) return false;
		synchronized (fila) {
			descartarVelhas(fila);
			return fila.size() >= maximo;
		}
	}

	/** Conta mais uma tentativa; devolve true se ela ainda coube no limite. */
	public boolean registrar(String chave) {
		if (registros.size() > LIMPEZA_ACIMA_DE) limpar();
		Deque<Long> fila = registros.computeIfAbsent(chave, k -> new ArrayDeque<>());
		synchronized (fila) {
			descartarVelhas(fila);
			if (fila.size() >= maximo) return false;
			fila.addLast(relogio.millis());
			return true;
		}
	}

	private void descartarVelhas(Deque<Long> fila) {
		long corte = relogio.millis() - janelaMs;
		while (!fila.isEmpty() && fila.peekFirst() <= corte) fila.removeFirst();
	}

	private void limpar() {
		registros.entrySet().removeIf(e -> {
			synchronized (e.getValue()) {
				descartarVelhas(e.getValue());
				return e.getValue().isEmpty();
			}
		});
	}
}
