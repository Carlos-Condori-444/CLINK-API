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
class AdminServiceImplTest {
    @Mock UsuarioRepository usuarios;
    @Mock PlanRepository planes;
    @Mock EnlaceRepository enlaces;
    @Mock AuditoriaAdminRepository auditoria;
    @InjectMocks AdminServiceImpl servicio;

    private final Usuario admin = Usuario.builder().id(1L).build();
    private final Usuario usuario = Usuario.builder().id(2L).activo(true)
            .plan(Plan.builder().nombre("Básico").limiteRecursos(5).build()).build();

    @Test
    void cambiaElPlanYRegistraQuienHizoElCambio() {
        var plan = Plan.builder().nombre("Premium").limiteRecursos(50).build();
        var solicitud = new CambiarPlanRequest();
        solicitud.setPlanId(3L);
        when(usuarios.findById(1L)).thenReturn(Optional.of(admin));
        when(usuarios.findById(2L)).thenReturn(Optional.of(usuario));
        when(planes.findById(3L)).thenReturn(Optional.of(plan));

        var respuesta = servicio.cambiarPlan(1L, 2L, solicitud);

        assertThat(respuesta.getPlanNombre()).isEqualTo("Premium");
        assertThat(respuesta.getLimiteRecursos()).isEqualTo(50);
        verify(usuarios).save(usuario);
        var registro = ArgumentCaptor.forClass(AuditoriaAdmin.class);
        verify(auditoria).save(registro.capture());
        assertThat(registro.getValue().getAdmin()).isSameAs(admin);
        assertThat(registro.getValue().getUsuarioAfectado()).isSameAs(usuario);
        assertThat(registro.getValue().getAccion()).isEqualTo("CAMBIO_PLAN");
    }

    @Test
    void desactivaLaCuentaYRegistraLaAccion() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(admin));
        when(usuarios.findById(2L)).thenReturn(Optional.of(usuario));

        assertThat(servicio.cambiarEstado(1L, 2L).getActivo()).isFalse();
        verify(usuarios).save(usuario);
        verify(auditoria).save(argThat(registro -> "CAMBIO_ESTADO".equals(registro.getAccion())
                && "Usuario desactivado".equals(registro.getDetalle())));
    }

    @Test
    void listaUsuariosConLosRecursosQueHanUsado() {
        when(usuarios.findAll()).thenReturn(List.of(usuario));
        when(enlaces.countByUsuarioIdAndEstadoNot(2L, "ELIMINADO")).thenReturn(3L);

        assertThat(servicio.listarUsuarios()).singleElement()
                .satisfies(dto -> assertThat(dto.getRecursosUsados()).isEqualTo(3L));
    }
}
