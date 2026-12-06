package com.example.nazomocambique.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.nazomocambique.model.RegistroAdmin;

public interface RegistroAdminRepository extends JpaRepository<RegistroAdmin, Long> {

	@Query("""
			select r from RegistroAdmin r
			where (cast(:termo as String) is null
			       or lower(r.usuario) like lower(concat('%', cast(:termo as String), '%'))
			       or lower(r.acao) like lower(concat('%', cast(:termo as String), '%'))
			       or lower(r.detalhe) like lower(concat('%', cast(:termo as String), '%')))
			order by r.quando desc, r.id desc
			""")
	Page<RegistroAdmin> buscar(@Param("termo") String termo, Pageable pageable);
}
