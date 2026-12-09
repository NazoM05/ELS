package com.example.nazomocambique.service;

import java.util.Set;

/** Tamanhos de um produto que estavam esgotados e voltaram a ter estoque (disparado ao salvar o produto). */
public record ReposicaoEstoqueEvent(Long produtoId, Set<String> tamanhos) {
}
