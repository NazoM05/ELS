package com.example.nazomocambique.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.nazomocambique.model.Usuario;
import com.example.nazomocambique.repository.AvaliacaoRepository;
import com.example.nazomocambique.repository.AvisoEstoqueRepository;
import com.example.nazomocambique.repository.CarrinhoSalvoRepository;
import com.example.nazomocambique.repository.CartaoSalvoRepository;
import com.example.nazomocambique.repository.CodigoRedefinicaoSenhaRepository;
import com.example.nazomocambique.repository.EnderecoUsuarioRepository;

@ExtendWith(MockitoExtension.class)
class AnonimizacaoContaServiceTests {

    @Mock EnderecoUsuarioRepository enderecoRepository;
    @Mock CartaoSalvoRepository cartaoRepository;
    @Mock AvisoEstoqueRepository avisoEstoqueRepository;
    @Mock AvaliacaoRepository avaliacaoRepository;
    @Mock CarrinhoSalvoRepository carrinhoRepository;
    @Mock CodigoRedefinicaoSenhaRepository codigoRepository;
    @Mock com.example.nazomocambique.repository.PedidoRepository pedidoRepository;
    @Mock org.springframework.context.ApplicationEventPublisher eventos;

    @InjectMocks AnonimizacaoContaService service;

    @Test
    void removeDadosPessoaisDispensaveisEPreservaIdentificadorComercial() {
        Usuario usuario = new Usuario();
        usuario.setId(42L);
        usuario.setUsername("pessoa@example.com");
        usuario.setEmail("pessoa@example.com");
        usuario.setSenha("hash");
        usuario.setNome("Pessoa Exemplo");
        usuario.setCpf("12345678901");
        usuario.setTelefone("51999999999");
        usuario.setCep("90010000");
        usuario.setEndereco("Rua Exemplo");
        usuario.setNumero("123");
        usuario.setComplemento("Apto 2");
        usuario.setBairro("Centro");
        usuario.setCidade("Porto Alegre");
        usuario.setUf("RS");
        usuario.setServicoFretePreferido("PAC");

        service.anonimizarDadosDispensaveis(usuario);

        assertEquals("conta-encerrada-42@invalid.local", usuario.getUsername());
        assertEquals(usuario.getUsername(), usuario.getEmail());
        assertEquals("Conta encerrada", usuario.getNome());
        assertNull(usuario.getSenha());
        assertNull(usuario.getCpf());
        assertNull(usuario.getTelefone());
        assertNull(usuario.getCep());
        assertNull(usuario.getEndereco());
        assertNull(usuario.getNumero());
        assertNull(usuario.getComplemento());
        assertNull(usuario.getBairro());
        assertNull(usuario.getCidade());
        assertNull(usuario.getUf());
        assertNull(usuario.getServicoFretePreferido());

        verify(enderecoRepository).deleteAllByUsuarioId(42L);
        verify(cartaoRepository).deleteAllByUsuarioId(42L);
        verify(avisoEstoqueRepository).deleteAllByEmailIgnoreCase("pessoa@example.com");
        verify(avaliacaoRepository).anonimizarPorUsuarioId(42L);
        verify(carrinhoRepository).deleteById(42L);
        verify(codigoRepository).deleteByUsuario(usuario);
        verify(eventos).publishEvent(new ContaAnonimizadaEvent(42L, java.util.List.of("NAZO-USR-42")));
    }
}
