package com.example.nazomocambique.service;

import com.example.nazomocambique.model.StatusPedido;

/** Aviso interno: o pedido entrou nesta etapa (criado, pago, enviado, entregue ou cancelado). */
public record PedidoStatusEvent(Long pedidoId, StatusPedido status) {
}
