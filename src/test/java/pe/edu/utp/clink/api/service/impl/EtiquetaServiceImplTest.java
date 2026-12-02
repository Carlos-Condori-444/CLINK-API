package pe.edu.utp.clink.api.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.utp.clink.api.entity.*;
import pe.edu.utp.clink.api.dto.request.*;
import pe.edu.utp.clink.api.exception.*;
import pe.edu.utp.clink.api.repository.*;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EtiquetaServiceImplTest {
    @Mock EtiquetaRepository etiquetas;
    @Mock EnlaceEtiquetaRepository asignaciones;
    @Mock EnlaceRepository enlaces;
    @Mock UsuarioRepository usuarios;
    @InjectMocks EtiquetaServiceImpl servicio;

    private final Usuario titular = Usuario.builder().id(1L)
            .plan(Plan.builder().permiteEtiquetas(true).build()).build();
    private final Etiqueta etiqueta = Etiqueta.builder().id(2L).nombre("Ventas").usuario(titular).build();
    private final Enlace enlace = Enlace.builder().id(3L).usuario(titular).build();
    private final EnlaceEtiquetaId id = new EnlaceEtiquetaId(3L, 2L);

    @Test
    void creaEtiquetaConNombreYColor() {
        var solicitud = new EtiquetaRequest();
        solicitud.setNombre("Ventas");
        solicitud.setColor("#FF0000");
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));
        when(etiquetas.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        var respuesta = servicio.crear(1L, solicitud);

        assertThat(respuesta.getNombre()).isEqualTo("Ventas");
        assertThat(respuesta.getColor()).isEqualTo("#FF0000");
    }

    @Test
    void rechazaUnNombreDuplicado() {
        var solicitud = new EtiquetaRequest();
        solicitud.setNombre("Ventas");
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));
        when(etiquetas.existsByUsuarioIdAndNombre(1L, "Ventas")).thenReturn(true);

        assertThatThrownBy(() -> servicio.crear(1L, solicitud)).isInstanceOf(BusinessException.class);
        verify(etiquetas, never()).save(any());
    }

    @Test
    void listaYEliminaEtiquetasDelTitular() {
        when(etiquetas.findByUsuarioId(1L)).thenReturn(List.of(etiqueta));
        when(etiquetas.findById(2L)).thenReturn(Optional.of(etiqueta));

        assertThat(servicio.listar(1L)).singleElement()
                .satisfies(dto -> assertThat(dto.getNombre()).isEqualTo("Ventas"));
        assertThatThrownBy(() -> servicio.eliminar(4L, 2L)).isInstanceOf(BusinessException.class);
        servicio.eliminar(1L, 2L);
        verify(etiquetas).delete(etiqueta);
    }

    @Test
    void guardaLaAsignacionConSuClaveCompuesta() {
        when(enlaces.findById(3L)).thenReturn(Optional.of(enlace));
        when(etiquetas.findById(2L)).thenReturn(Optional.of(etiqueta));
        var captura = ArgumentCaptor.forClass(EnlaceEtiqueta.class);

        servicio.asignarAEnlace(1L, 3L, 2L);

        verify(asignaciones).save(captura.capture());
        assertThat(captura.getValue().getId()).isEqualTo(id);
        assertThat(captura.getValue().getEtiqueta()).isSameAs(etiqueta);
        assertThat(captura.getValue().getEnlace()).isSameAs(enlace);
    }

    @Test
    void soloQuitaAsignacionesExistentes() {
        when(enlaces.findById(3L)).thenReturn(Optional.of(enlace));

        assertThatThrownBy(() -> servicio.quitarDeEnlace(1L, 3L, 2L)).isInstanceOf(BusinessException.class);
        verify(asignaciones, never()).deleteById(any());

        when(asignaciones.existsById(id)).thenReturn(true);
        servicio.quitarDeEnlace(1L, 3L, 2L);
        verify(asignaciones).deleteById(id);
    }
}
