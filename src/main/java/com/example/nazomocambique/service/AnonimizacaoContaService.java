package com.example.nazomocambique.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.CarrinhoSalvoRepository;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.CodigoRedefinicaoSenhaRepository;
import com.example.nazomocambique.repository.EnderecoUsuarioRepository;

/**
 * Remove dados pessoais que não são necessários à manutenção do histórico comercial.
 * Pedidos e documentos fiscais não são alterados: podem conter dados necessários a obrigações legais,
 * atendimento de compras em andamento e exercício regular de direitos.
 */
@Service
public class AnonimizacaoContaService {

    private final EnderecoUsuarioRepository enderecoRepository;
    private final CartaoSalvoRepository cartaoRepository;
    private final AvisoEstoqueRepository avisoEstoqueRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final CarrinhoSalvoRepository carrinhoRepository;
    private final CodigoRedefinicaoSenhaRepository codigoRepository;
    private final PedidoRepository pedidoRepository;
    private final org.springframework.context.ApplicationEventPublisher eventos;

    public AnonimizacaoContaService(EnderecoUsuarioRepository enderecoRepository,
            CartaoSalvoRepository cartaoRepository, AvisoEstoqueRepository avisoEstoqueRepository,
            AvaliacaoRepository avaliacaoRepository, CarrinhoSalvoRepository carrinhoRepository,
            CodigoRedefinicaoSenhaRepository codigoRepository, PedidoRepository pedidoRepository,
            org.springframework.context.ApplicationEventPublisher eventos) {
        this.pedidoRepository = pedidoRepository;
        this.eventos = eventos;
        this.carrinhoRepository = carrinhoRepository;
        this.codigoRepository = codigoRepository;
        this.enderecoRepository = enderecoRepository;
        this.cartaoRepository = cartaoRepository;
        this.avisoEstoqueRepository = avisoEstoqueRepository;
        this.avaliacaoRepository = avaliacaoRepository;
    }

    @Transactional
    public void anonimizarDadosDispensaveis(Usuario usuario) {
        String emailAnterior = usuario.getEmail() != null ? usuario.getEmail() : usuario.getUsername();

        // Remove dados de contato e endereço do cadastro principal.
        usuario.setNome("Conta encerrada");
        usuario.setUsername("conta-encerrada-" + usuario.getId() + "@invalid.local");
        usuario.setEmail(usuario.getUsername());
        usuario.setSenha(null);
        usuario.setCpf(null);
        usuario.setDataNascimento(null);
        usuario.setTelefone(null);
        usuario.setCep(null);
        usuario.setEndereco(null);
        usuario.setNumero(null);
        usuario.setComplemento(null);
        usuario.setBairro(null);
        usuario.setCidade(null);
        usuario.setUf(null);
        usuario.setServicoFretePreferido(null);

        // Dados pessoais auxiliares e tokens de pagamento não são necessários após o encerramento.
        enderecoRepository.deleteAllByUsuarioId(usuario.getId());
        cartaoRepository.deleteAllByUsuarioId(usuario.getId());
        if (emailAnterior != null && !emailAnterior.isBlank()) {
            avisoEstoqueRepository.deleteAllByEmailIgnoreCase(emailAnterior);
        }

        // Carrinho guardado na conta e códigos de nova senha não têm utilidade depois do encerramento.
        carrinhoRepository.deleteById(usuario.getId());
        codigoRepository.deleteByUsuario(usuario);

        // Mantém nota/agregados, mas retira nome público e texto livre de avaliação.
        avaliacaoRepository.anonimizarPorUsuarioId(usuario.getId());

        // Cadastros de cliente no Asaas: um da conta (cartão salvo) e um por pedido (Pix e cobrança hospedada).
        java.util.List<String> referencias = new java.util.ArrayList<>();
        referencias.add("NAZO-USR-" + usuario.getId());
        pedidoRepository.codigosDaConta(usuario.getId()).forEach(c -> referencias.add("NAZO-" + c));
        eventos.publishEvent(new ContaAnonimizadaEvent(usuario.getId(), java.util.List.copyOf(referencias)));
    }
}
