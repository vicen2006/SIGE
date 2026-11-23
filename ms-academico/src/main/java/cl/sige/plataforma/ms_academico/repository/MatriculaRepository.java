package cl.sige.plataforma.ms_academico.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.sige.plataforma.ms_academico.domain.Matricula;
import cl.sige.plataforma.ms_academico.domain.enums.EstadoMatricula;

public interface MatriculaRepository extends JpaRepository<Matricula, Long> {

    Optional<Matricula> findByEstudianteIdAndEstado(Long estudianteId, EstadoMatricula estado);

    @Query("""
            select m from Matricula m
            where (:cursoId is null or m.curso.id = :cursoId)
              and (:estudianteId is null or m.estudianteId = :estudianteId)
              and (:estado is null or m.estado = :estado)
            order by m.id desc
            """)
    List<Matricula> buscar(@Param("cursoId") Long cursoId,
                           @Param("estudianteId") Long estudianteId,
                           @Param("estado") EstadoMatricula estado);

}