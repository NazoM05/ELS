package com.example.nazomocambique.model;

import java.time.LocalDateTime;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Column;

/**
 * Código de redefinição de senha: uma linha por usuário (a linha é reaproveitada a cada novo código).
 * Por isso os contadores de janela (falhas e solicitações) ficam aqui: pedir outro código troca o segredo,
 * mas NÃO zera o que já foi gasto na janela, senão o limite de tentativas seria contornável pedindo códigos novos.
 */
@Entity
public class CodigoRedefinicaoSenha {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;


    @Column(nullable = false, length = 100)
    private String codigoHash;
    @Column(nullable = false)
    private LocalDateTime criadoEm;
    @Column(nullable = false)
    private LocalDateTime expiraEm;
    /** Erros de digitação do código ATUAL; volta a zero quando um código novo é gerado. */
    @Column(nullable = false)
    private int tentativas;
    @Column(nullable = false)
    private boolean utilizado;

    /** Erros de código somados entre todos os códigos do usuário dentro da janela (não zera ao pedir código novo). */
    @Column(nullable = false)
    @ColumnDefault("0")
    private int falhasJanela;
    private LocalDateTime janelaFalhasInicio;

    /** Códigos enviados dentro da janela (limita o envio de e-mails para a mesma conta). */
    @Column(nullable = false)
    @ColumnDefault("0")
    private int solicitacoesJanela;
    private LocalDateTime janelaSolicitacoesInicio;


    protected CodigoRedefinicaoSenha() {}

    public CodigoRedefinicaoSenha(Usuario usuario, String codigoHash, LocalDateTime criadoEm, LocalDateTime expiraEm) {
        this.usuario = usuario;
        this.codigoHash = codigoHash;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
        this.tentativas = 0;
        this.utilizado = false;
    }
    public Long getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getCodigoHash() { return codigoHash; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public LocalDateTime getExpiraEm() { return expiraEm; }
    public int getTentativas() { return tentativas; }
    public boolean isUtilizado() { return utilizado; }
    public void marcarUtilizado() { utilizado = true; }
    public boolean estaExpirado(LocalDateTime agora) { return agora.isAfter(expiraEm); }

    /** Troca o segredo mantendo a mesma linha: zera só o que é do código antigo, nunca os contadores de janela. */
    public void renovar(String novoHash, LocalDateTime novoCriadoEm, LocalDateTime novoExpiraEm) {
        this.codigoHash = novoHash;
        this.criadoEm = novoCriadoEm;
        this.expiraEm = novoExpiraEm;
        this.tentativas = 0;
        this.utilizado = false;
    }

    private static boolean janelaAtiva(LocalDateTime inicio, LocalDateTime agora, int minutos) {
        return inicio != null && !agora.isAfter(inicio.plusMinutes(minutos));
    }

    /** Erros de código na janela corrente (0 se a janela já terminou). */
    public int falhasNaJanela(LocalDateTime agora, int minutos) {
        return janelaAtiva(janelaFalhasInicio, agora, minutos) ? falhasJanela : 0;
    }

    /** Conta um código errado: no código atual e na janela. A janela começa no primeiro erro e é fixa. */
    public void registrarFalha(LocalDateTime agora, int minutos) {
        tentativas++;
        if (!janelaAtiva(janelaFalhasInicio, agora, minutos)) {
            janelaFalhasInicio = agora;
            falhasJanela = 0;
        }
        falhasJanela++;
    }

    /** Depois de uma redefinição concluída as falhas antigas deixam de valer. */
    public void zerarFalhas() {
        falhasJanela = 0;
        janelaFalhasInicio = null;
    }

    /** Códigos enviados na janela corrente (0 se a janela já terminou). */
    public int solicitacoesNaJanela(LocalDateTime agora, int minutos) {
        return janelaAtiva(janelaSolicitacoesInicio, agora, minutos) ? solicitacoesJanela : 0;
    }

    public void registrarSolicitacao(LocalDateTime agora, int minutos) {
        if (!janelaAtiva(janelaSolicitacoesInicio, agora, minutos)) {
            janelaSolicitacoesInicio = agora;
            solicitacoesJanela = 0;
        }
        solicitacoesJanela++;
    }
}
