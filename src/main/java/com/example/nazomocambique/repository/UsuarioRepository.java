package com.example.nazomocambique.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.nazomocambique.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>{

	Optional<Usuario> findByUsername(String username);

	Optional<Usuario> findByUsernameIgnoreCase(String username);

	// O e-mail da conta é o username; a checagem ignora maiúsculas/minúsculas para não duplicar
	boolean existsByUsernameIgnoreCase(String username);

	boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

	boolean existsByCpfAndIdNot(String cpf, Long id);

	/** Quantas contas ativas têm o perfil (usado para nunca deixar a loja sem administrador). */
	long countByRoleAndAtivoTrue(String role);


	/**
	 * Trava a linha do usuário até o fim da transação (SELECT ... FOR UPDATE). A carteira usa isto para
	 * serializar créditos e débitos da mesma conta. Nativa de propósito: a entidade é JOINED e um lock
	 * por JPQL poderia virar outer join, que o PostgreSQL não aceita com FOR UPDATE.
	 */
	@Query(value = "select id from usuario where id = :id for update", nativeQuery = true)
	Optional<Long> travarPorId(@Param("id") Long id);

}
