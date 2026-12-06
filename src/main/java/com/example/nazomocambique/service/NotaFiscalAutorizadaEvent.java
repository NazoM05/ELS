package com.example.nazomocambique.service;

/** Aviso interno: a NF-e deste pedido acabou de ser autorizada pela SEFAZ (dispara o e-mail "Sua nota fiscal"). */
public record NotaFiscalAutorizadaEvent(Long pedidoId) {
}
