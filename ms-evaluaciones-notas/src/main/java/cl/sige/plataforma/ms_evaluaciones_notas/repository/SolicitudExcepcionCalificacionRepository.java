package cl.sige.plataforma.ms_evaluaciones_notas.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.sige.plataforma.ms_evaluaciones_notas.domain.SolicitudExcepcionCalificacion;
import cl.sige.plataforma.ms_evaluaciones_notas.domain.enums.EstadoSolicitud;

public interface SolicitudExcepcionCalificacionRepository extends JpaRepository<SolicitudExcepcionCalificacion, Long> {
    List<SolicitudExcepcionCalificacion> findByEstado(EstadoSolicitud estado);

    boolean existsByCalificacionIdAndEstado(Long calificacionId, EstadoSolicitud estado);

    @Query("""
            SELECT s FROM SolicitudExcepcionCalificacion s JOIN FETCH s.calificacion
            WHERE (:estado IS NULL OR s.estado = :estado)
              AND (:calificacionId IS NULL OR s.calificacion.id = :calificacionId)
            ORDER BY s.fechaSolicitud DESC, s.id DESC
            """)
    List<SolicitudExcepcionCalificacion> buscar(@Param("estado") EstadoSolicitud estado,
                                                @Param("calificacionId") Long calificacionId);

}
