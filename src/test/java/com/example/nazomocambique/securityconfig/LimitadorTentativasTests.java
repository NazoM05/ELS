package com.example.nazomocambique.securityconfig;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LimitadorTentativasTests {

	/** Relógio que anda só quando o teste manda. */
	static class Relogio extends Clock {
		long agora = 1_000_000L;
		@Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
		@Override public Clock withZone(java.time.ZoneId z) { return this; }
		@Override public Instant instant() { return Instant.ofEpochMilli(agora); }
		@Override public long millis() { return agora; }
	}

	@Test
	void bloqueiaAposOMaximoELiberaQuandoAJanelaPassa() {
		Relogio r = new Relogio();
		LimitadorTentativas l = new LimitadorTentativas(3, Duration.ofMinutes(10), r);
		assertTrue(l.registrar("1.1.1.1"));
		assertTrue(l.registrar("1.1.1.1"));
		assertTrue(l.registrar("1.1.1.1"));
		assertTrue(l.bloqueado("1.1.1.1"));
		assertFalse(l.registrar("1.1.1.1"));
		assertFalse(l.bloqueado("2.2.2.2"), "outro IP não é afetado");
		r.agora += Duration.ofMinutes(11).toMillis();
		assertFalse(l.bloqueado("1.1.1.1"));
		assertTrue(l.registrar("1.1.1.1"));
	}
}
