package com.example.nazomocambique.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.example.nazomocambique.model.CodigoRedefinicaoSenha;
import com.example.nazomocambique.model.Usuario;

import jakarta.persistence.LockModeType;

public interface CodigoRedefinicaoSenhaRepository extends JpaRepository<CodigoRedefinicaoSenha, Long> {
    Optional<CodigoRedefinicaoSenha> findByUsuario(Usuario usuario);

    /**
     * Mesma busca, mas trava a linha até o fim da transação. Sem isso, várias requisições simultâneas leem o
     * mesmo contador (ex.: 0 tentativas) e todas passam pelo limite antes de qualquer uma gravar o erro.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CodigoRedefinicaoSenha c where c.usuario = :usuario")
    Optional<CodigoRedefinicaoSenha> findComBloqueioByUsuario(@Param("usuario") Usuario usuario);

    void deleteByUsuario(Usuario usuario);
}
