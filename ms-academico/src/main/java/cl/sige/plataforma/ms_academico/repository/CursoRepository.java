package cl.sige.plataforma.ms_academico.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.sige.plataforma.ms_academico.domain.Curso;

public interface CursoRepository extends JpaRepository<Curso, Long> {

    List<Curso> findByPeriodoAcademicoId(Long periodoAcademicoId);

    boolean existsByNivelEducativoIdAndPeriodoAcademicoIdAndParalelo(Long nivelEducativoId, Long periodoAcademicoId, String paralelo);

}