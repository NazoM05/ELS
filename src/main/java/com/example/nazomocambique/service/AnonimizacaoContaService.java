package com.example.nazomocambique.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.CarrinhoSalvoRepository;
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

    public AnonimizacaoContaService(EnderecoUsuarioRepository enderecoRepository,
            CartaoSalvoRepository cartaoRepository, AvisoEstoqueRepository avisoEstoqueRepository,
            AvaliacaoRepository avaliacaoRepository, CarrinhoSalvoRepository carrinhoRepository,
            CodigoRedefinicaoSenhaRepository codigoRepository) {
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
    }
}
