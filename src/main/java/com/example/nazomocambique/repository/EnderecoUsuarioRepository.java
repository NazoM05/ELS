package com.example.nazomocambique.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.nazomocambique.model.EnderecoUsuario;

public interface EnderecoUsuarioRepository extends JpaRepository<EnderecoUsuario, Long> {

	/** Padrão primeiro, depois do mais antigo para o mais novo. */
	List<EnderecoUsuario> findByUsuarioIdOrderByPadraoDescIdAsc(Long usuarioId);

	/** Sempre buscar pelo dono: ninguém altera o endereço de outra conta trocando o id na tela. */
	Optional<EnderecoUsuario> findByIdAndUsuarioId(Long id, Long usuarioId);

	Optional<EnderecoUsuario> findFirstByUsuarioIdAndPadraoTrue(Long usuarioId);

	List<EnderecoUsuario> findByUsuarioIdAndTag(Long usuarioId, String tag);

	long countByUsuarioId(Long usuarioId);

	/** Remove os endereços pessoais salvos quando a conta é encerrada. */
	void deleteAllByUsuarioId(Long usuarioId);
}
