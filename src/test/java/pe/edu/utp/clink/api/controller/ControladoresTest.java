package pe.edu.utp.clink.api.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import pe.edu.utp.clink.api.dto.request.*;
import pe.edu.utp.clink.api.dto.response.*;
import pe.edu.utp.clink.api.entity.Usuario;
import pe.edu.utp.clink.api.exception.BusinessException;
import pe.edu.utp.clink.api.security.UsuarioDetails;
import pe.edu.utp.clink.api.service.*;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ControladoresTest {
    private final UsuarioDetails titular = new UsuarioDetails(Usuario.builder().id(1L).rol("USER").build());

    @Test
    void authDevuelveElRegistroYElInicioDeSesion() {
        var servicio = mock(AuthService.class);
        var controlador = new AuthController(servicio);
        var registro = new RegistroRequest();
        var login = new LoginRequest();
        var usuario = UsuarioResponse.builder().id(1L).build();
        var sesion = AuthResponse.builder().token("token-de-prueba").build();
        when(servicio.registrar(registro)).thenReturn(usuario);
        when(servicio.login(login)).thenReturn(sesion);

        var creado = controlador.registrar(registro);
        assertThat(creado.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(creado.getBody()).isSameAs(usuario);
        assertThat(controlador.login(login).getBody()).isSameAs(sesion);
    }

    @Test
    void perfilAutorizaAlTitularYAlAdministrador() {
        var servicio = mock(AuthService.class);
        var controlador = new AuthController(servicio);
        var admin = new UsuarioDetails(Usuario.builder().id(9L).rol("ADMIN").build());
        var usuario = UsuarioResponse.builder().id(1L).build();
        when(servicio.obtenerPerfil(1L)).thenReturn(usuario);

        assertThat(controlador.perfil(2L, titular).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(servicio);
        assertThat(controlador.perfil(1L, titular).getBody()).isSameAs(usuario);
        assertThat(controlador.perfil(1L, admin).getBody()).isSameAs(usuario);
    }

    @Test
    void administraUsuariosConElIdDelAdministrador() {
        var servicio = mock(AdminService.class);
        var controlador = new AdminController(servicio);
        var usuario = UsuarioResponse.builder().id(2L).build();
        var solicitud = new CambiarPlanRequest();
        when(servicio.listarUsuarios()).thenReturn(List.of(usuario));
        when(servicio.cambiarPlan(1L, 2L, solicitud)).thenReturn(usuario);
        when(servicio.cambiarEstado(1L, 2L)).thenReturn(usuario);

        assertThat(controlador.listarUsuarios().getBody()).containsExactly(usuario);
        assertThat(controlador.cambiarPlan(2L, titular, solicitud).getBody()).isSameAs(usuario);
        assertThat(controlador.cambiarEstado(2L, titular).getBody()).isSameAs(usuario);
    }

    @Test
    void devuelveLasCampanasYEnviaSusCambiosConElIdDelTitular() {
        var servicio = mock(CampanaService.class);
        var controlador = new CampanaController(servicio);
        var solicitud = new CampanaRequest();
        var campana = CampanaResponse.builder().id(2L).build();
        when(servicio.crear(1L, solicitud)).thenReturn(campana);
        when(servicio.listar(1L)).thenReturn(List.of(campana));
        when(servicio.obtener(1L, 2L)).thenReturn(campana);

        var creada = controlador.crear(titular, solicitud);
        assertThat(creada.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(creada.getBody()).isSameAs(campana);
        assertThat(controlador.listar(titular).getBody()).containsExactly(campana);
        assertThat(controlador.obtener(2L, titular).getBody()).isSameAs(campana);
        assertThat(controlador.asignarEnlace(2L, 3L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(controlador.quitarEnlace(2L, 3L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(controlador.eliminar(2L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(servicio).asignarEnlace(1L, 2L, 3L);
        verify(servicio).quitarEnlace(1L, 2L, 3L);
        verify(servicio).eliminar(1L, 2L);
    }

    @Test
    void consultaEstadisticasTrasComprobarElAccesoAlEnlace() {
        var clics = mock(ClickService.class);
        var enlaces = mock(EnlaceService.class);
        var controlador = new ClickController(clics, enlaces);
        when(clics.estadisticasPorDispositivo(2L)).thenReturn(Map.of("MOVIL", 3L));
        when(clics.estadisticasPorFuente(2L)).thenReturn(Map.of("directo", 5L));

        assertThat(controlador.estadisticasPorDispositivo(2L, titular).getBody()).containsEntry("MOVIL", 3L);
        assertThat(controlador.estadisticasPorFuente(2L, titular).getBody()).containsEntry("directo", 5L);
        var orden = inOrder(enlaces, clics);
        orden.verify(enlaces).obtener(1L, 2L);
        orden.verify(clics).estadisticasPorDispositivo(2L);
        orden.verify(enlaces).obtener(1L, 2L);
        orden.verify(clics).estadisticasPorFuente(2L);
    }

    @Test
    void noConsultaEstadisticasCuandoElServicioRechazaElAcceso() {
        var clics = mock(ClickService.class);
        var enlaces = mock(EnlaceService.class);
        var controlador = new ClickController(clics, enlaces);
        when(enlaces.obtener(1L, 2L)).thenThrow(new BusinessException("Sin permiso"));

        assertThatThrownBy(() -> controlador.estadisticasPorFuente(2L, titular))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(clics);
    }

    @Test
    void respondeConLaUbicacionDelEnlaceYEnviaLosDatosDelClic() {
        var servicio = mock(EnlaceService.class);
        var controlador = new EnlaceController(servicio);
        var solicitud = new MockHttpServletRequest();
        solicitud.setRemoteAddr("192.0.2.1");
        solicitud.addHeader("User-Agent", "Navegador de prueba");
        solicitud.addHeader("Referer", "https://ref.example");
        when(servicio.redirigir("abc", "192.0.2.1", "Navegador de prueba", "https://ref.example"))
                .thenReturn("https://example.com");

        var respuesta = controlador.redirigir("abc", solicitud);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(respuesta.getHeaders().getLocation()).isEqualTo(URI.create("https://example.com"));
    }

    @Test
    void creaConsultaYEliminaEnlacesConElIdDelTitular() {
        var servicio = mock(EnlaceService.class);
        var controlador = new EnlaceController(servicio);
        var solicitud = new EnlaceRequest();
        var enlace = EnlaceResponse.builder().id(2L).build();
        when(servicio.crear(1L, solicitud)).thenReturn(enlace);
        when(servicio.listar(1L)).thenReturn(List.of(enlace));
        when(servicio.obtener(1L, 2L)).thenReturn(enlace);

        var creado = controlador.crear(titular, solicitud);
        assertThat(creado.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(creado.getBody()).isSameAs(enlace);
        assertThat(controlador.listar(titular).getBody()).containsExactly(enlace);
        assertThat(controlador.obtener(2L, titular).getBody()).isSameAs(enlace);
        assertThat(controlador.eliminar(2L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(servicio).eliminar(1L, 2L);
    }

    @Test
    void devuelveEtiquetasYEnviaLosCambiosConElIdDelTitular() {
        var servicio = mock(EtiquetaService.class);
        var controlador = new EtiquetaController(servicio);
        var solicitud = new EtiquetaRequest();
        var etiqueta = EtiquetaResponse.builder().id(2L).build();
        when(servicio.crear(1L, solicitud)).thenReturn(etiqueta);
        when(servicio.listar(1L)).thenReturn(List.of(etiqueta));

        var creada = controlador.crear(titular, solicitud);
        assertThat(creada.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(creada.getBody()).isSameAs(etiqueta);
        assertThat(controlador.listar(titular).getBody()).containsExactly(etiqueta);
        assertThat(controlador.asignar(3L, 2L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(controlador.quitar(3L, 2L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(controlador.eliminar(2L, titular).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(servicio).asignarAEnlace(1L, 3L, 2L);
        verify(servicio).quitarDeEnlace(1L, 3L, 2L);
        verify(servicio).eliminar(1L, 2L);
    }

    @Test
    void creaYConsultaLosQrDelTitular() {
        var servicio = mock(QrService.class);
        var controlador = new QrController(servicio);
        var solicitud = new QrRequest();
        var qr = QrResponse.builder().id(2L).build();
        when(servicio.crear(1L, solicitud)).thenReturn(qr);
        when(servicio.listar(1L)).thenReturn(List.of(qr));
        when(servicio.obtener(1L, 2L)).thenReturn(qr);

        var creado = controlador.crear(titular, solicitud);
        assertThat(creado.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(creado.getBody()).isSameAs(qr);
        assertThat(controlador.listar(titular).getBody()).containsExactly(qr);
        assertThat(controlador.obtener(2L, titular).getBody()).isSameAs(qr);
    }

    @Test
    void entregaElQrComoPngYRedirigeAlDestino() {
        var servicio = mock(QrService.class);
        var controlador = new QrController(servicio);
        byte[] bytes = {1, 2, 3};
        when(servicio.descargarImagen(1L, 2L)).thenReturn(bytes);
        when(servicio.redirigir("abc")).thenReturn("https://example.com");

        var descarga = controlador.descargar(2L, titular);
        assertThat(descarga.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
        assertThat(descarga.getBody()).containsExactly(bytes);
        var redireccion = controlador.redirigir("abc");
        assertThat(redireccion.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(redireccion.getHeaders().getLocation()).isEqualTo(URI.create("https://example.com"));
    }

    @Test
    void entregaElExcelComoArchivoAdjunto() throws Exception {
        var servicio = mock(ReporteService.class);
        var controlador = new ReporteController(servicio);
        byte[] bytes = {1, 2, 3};
        when(servicio.exportarExcel(1L)).thenReturn(bytes);

        var respuesta = controlador.exportarExcel(titular);

        assertThat(respuesta.getHeaders().getContentDisposition().getFilename()).isEqualTo("enlaces.xlsx");
        assertThat(respuesta.getBody()).containsExactly(bytes);
    }
}
