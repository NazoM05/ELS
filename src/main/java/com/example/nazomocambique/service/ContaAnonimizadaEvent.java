package com.example.nazomocambique.service;

import java.util.List;

/**
 * Conta encerrada e anonimizada (publicado dentro da transação do encerramento). {@code referenciasAsaas} são as
 * referências externas dos cadastros de cliente que a loja criou no Asaas: a da conta e a de cada pedido.
 */
public record ContaAnonimizadaEvent(Long usuarioId, List<String> referenciasAsaas) {
}
