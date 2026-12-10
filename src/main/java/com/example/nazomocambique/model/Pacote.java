package com.example.nazomocambique.model;

/** Volume que será enviado, no formato que a cotação do Melhor Envio pede (gramas e centímetros). */
public record Pacote(int pesoGramas, int comprimentoCm, int larguraCm, int alturaCm) {
}
