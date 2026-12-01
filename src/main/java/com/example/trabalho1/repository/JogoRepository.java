package com.example.trabalho1.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.trabalho1.entity.Jogo;

public interface JogoRepository extends JpaRepository<Jogo, Long>, JpaSpecificationExecutor<Jogo> {

    boolean existsByDesenvolvedoraId(Long desenvolvedoraId);

    boolean existsByCategoriasId(Long categoriaId);

    /** Jogos que o usuário ainda não avaliou, já com desenvolvedora e categorias carregadas. */
    @EntityGraph(attributePaths = {"desenvolvedora", "categorias"})
    @Query("""
            SELECT j FROM Jogo j
            WHERE NOT EXISTS (
                SELECT a.id FROM Avaliacao a WHERE a.jogo = j AND a.usuario.id = :usuarioId
            )
            ORDER BY j.titulo
            """)
    List<Jogo> findNaoAvaliadosPor(@Param("usuarioId") Long usuarioId);
}
