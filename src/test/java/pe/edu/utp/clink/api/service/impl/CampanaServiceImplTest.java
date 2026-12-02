package pe.edu.utp.clink.api.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.utp.clink.api.entity.*;
import pe.edu.utp.clink.api.dto.request.*;
import pe.edu.utp.clink.api.exception.*;
import pe.edu.utp.clink.api.repository.*;

import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CampanaServiceImplTest {
    @Mock CampanaRepository campanas;
    @Mock EnlaceRepository enlaces;
    @Mock UsuarioRepository usuarios;
    @InjectMocks CampanaServiceImpl servicio;

    private final Usuario titular = Usuario.builder().id(1L)
            .plan(Plan.builder().permiteEtiquetas(true).build()).build();

    @Test
    void creaCampanaActivaConLasFechasSolicitadas() {
        var inicio = LocalDate.of(2026, 12, 1);
        var solicitud = new CampanaRequest();
        solicitud.setNombre("Verano");
        solicitud.setDescripcion("Promociones");
        solicitud.setFechaInicio(inicio);
        solicitud.setFechaFin(inicio.plusDays(2));
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));
        when(campanas.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        var respuesta = servicio.crear(1L, solicitud);

        assertThat(respuesta.getNombre()).isEqualTo("Verano");
        assertThat(respuesta.getDescripcion()).isEqualTo("Promociones");
        assertThat(respuesta.getFechaFin()).isEqualTo(inicio.plusDays(2));
        assertThat(respuesta.getActivo()).isTrue();
    }

    @Test
    void rechazaFechasInvertidas() {
        var solicitud = new CampanaRequest();
        solicitud.setFechaInicio(LocalDate.of(2026, 12, 2));
        solicitud.setFechaFin(LocalDate.of(2026, 12, 1));
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));

        assertThatThrownBy(() -> servicio.crear(1L, solicitud)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(campanas);
    }

    @Test
    void rechazaCampanaSiElPlanNoLaPermite() {
        titular.getPlan().setPermiteEtiquetas(false);
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));

        assertThatThrownBy(() -> servicio.crear(1L, new CampanaRequest()))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(campanas);
    }

    @Test
    void listaYRecuperaLasCampanasDelTitular() {
        var campana = Campana.builder().id(2L).usuario(titular).build();
        when(campanas.findByUsuarioId(1L)).thenReturn(List.of(campana));
        when(campanas.findById(2L)).thenReturn(Optional.of(campana));

        assertThat(servicio.listar(1L)).singleElement().satisfies(dto -> assertThat(dto.getId()).isEqualTo(2L));
        assertThat(servicio.obtener(1L, 2L).getId()).isEqualTo(2L);
        assertThatThrownBy(() -> servicio.obtener(3L, 2L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void eliminaSoloSiLaCampanaPerteneceAlUsuario() {
        var campana = Campana.builder().id(2L).usuario(titular).build();
        when(campanas.findById(2L)).thenReturn(Optional.of(campana));

        assertThatThrownBy(() -> servicio.eliminar(3L, 2L)).isInstanceOf(BusinessException.class);
        verify(campanas, never()).delete(any());
        servicio.eliminar(1L, 2L);
        verify(campanas).delete(campana);
    }

    @Test
    void asignaYQuitaElEnlaceDelTitular() {
        var campana = Campana.builder().id(2L).usuario(titular).build();
        var enlace = Enlace.builder().id(4L).usuario(titular).build();
        when(campanas.findById(2L)).thenReturn(Optional.of(campana));
        when(enlaces.findById(4L)).thenReturn(Optional.of(enlace));

        servicio.asignarEnlace(1L, 2L, 4L);
        assertThat(enlace.getCampana()).isSameAs(campana);
        servicio.quitarEnlace(1L, 2L, 4L);
        assertThat(enlace.getCampana()).isNull();
        verify(enlaces, times(2)).save(enlace);
    }
}
