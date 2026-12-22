package cl.sige.plataforma.ms_anotaciones.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import cl.sige.plataforma.ms_anotaciones.client.EstudiantesClient;
import cl.sige.plataforma.ms_anotaciones.client.IdentidadAccesoClient;
import cl.sige.plataforma.ms_anotaciones.domain.Anotacion;
import cl.sige.plataforma.ms_anotaciones.event.EventPublisher;
import cl.sige.plataforma.ms_anotaciones.repository.AnotacionRepository;

/**
 * Prueba unitaria (sin BD ni contexto Spring) del orden usado por la bandeja de anotaciones.
 */
class AnotacionServiceBuscarTest {

    private final AnotacionRepository anotacionRepository = mock(AnotacionRepository.class);
    private final AnotacionService anotacionService = new AnotacionService(
            anotacionRepository, mock(EstudiantesClient.class),
            mock(IdentidadAccesoClient.class), mock(EventPublisher.class));

    @Test
    @SuppressWarnings("unchecked")
    void buscarOrdenaPorFechaCreacionDescYDesempataPorIdDesc() {
        Page<Anotacion> vacia = new PageImpl<>(List.of());
        when(anotacionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(vacia);

        anotacionService.buscar(null, null, null, null, null, null, 1, 10);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(anotacionRepository).findAll(any(Specification.class), captor.capture());
        Pageable pageable = captor.getValue();

        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().toList()).containsExactly(
                Sort.Order.desc("fechaCreacion"),
                Sort.Order.desc("id"));
    }
}
