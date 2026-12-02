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

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QrServiceImplTest {
    @Mock QrRepository codigos;
    @Mock EnlaceRepository enlaces;
    @Mock UsuarioRepository usuarios;
    @InjectMocks QrServiceImpl servicio;

    private final Usuario titular = Usuario.builder().id(1L)
            .plan(Plan.builder().limiteRecursos(5).permiteQrPropio(true).build()).build();

    @Test
    void generaUnPngQueContieneLaUrlPublicaDelQr() throws Exception {
        var solicitud = new QrRequest();
        solicitud.setTipo("INDEPENDIENTE");
        solicitud.setUrlDestino("https://example.com");
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));
        when(codigos.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "publicBaseUrl", "https://qr.example.com");

        var respuesta = servicio.crear(1L, solicitud);

        var png = Base64.getDecoder().decode(respuesta.getImagenBase64());
        var imagen = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        var fuente = new com.google.zxing.client.j2se.BufferedImageLuminanceSource(imagen);
        var bitmap = new com.google.zxing.BinaryBitmap(new com.google.zxing.common.HybridBinarizer(fuente));
        assertThat(new com.google.zxing.qrcode.QRCodeReader().decode(bitmap).getText())
                .isEqualTo("https://qr.example.com/qr/" + respuesta.getCodigo());
        assertThat(respuesta.getUrlDestino()).isEqualTo("https://example.com");
    }

    @Test
    void usaLaUrlCortaAlCrearQrDeEnlacePropio() {
        var solicitud = new QrRequest();
        solicitud.setTipo("ENLACE");
        solicitud.setEnlaceId(2L);
        var enlace = Enlace.builder().usuario(titular).urlCorta("https://example.com/abc").build();
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));
        when(enlaces.findById(2L)).thenReturn(Optional.of(enlace));
        when(codigos.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        assertThat(servicio.crear(1L, solicitud).getUrlDestino()).isEqualTo(enlace.getUrlCorta());
    }

    @Test
    void rechazaQrIndependienteSiSeAgotoElCupoCompartido() {
        var solicitud = new QrRequest();
        solicitud.setTipo("INDEPENDIENTE");
        solicitud.setUrlDestino("https://example.com");
        when(usuarios.findById(1L)).thenReturn(Optional.of(titular));
        when(codigos.countByUsuarioIdAndActivoTrue(1L)).thenReturn(2L);
        when(enlaces.countByUsuarioIdAndEstadoNot(1L, "ELIMINADO")).thenReturn(3L);

        assertThatThrownBy(() -> servicio.crear(1L, solicitud)).isInstanceOf(BusinessException.class);
        verify(codigos, never()).save(any());
    }

    @Test
    void permiteConsultarYDescargarElQrSoloAlTitular() {
        var qr = Qr.builder().id(2L).codigo("abc").usuario(titular).build();
        when(codigos.findById(2L)).thenReturn(Optional.of(qr));
        when(codigos.findByUsuarioId(1L)).thenReturn(List.of(qr));

        assertThat(servicio.listar(1L)).singleElement().satisfies(dto -> assertThat(dto.getId()).isEqualTo(2L));
        assertThat(servicio.obtener(1L, 2L).getCodigo()).isEqualTo("abc");
        assertThat(servicio.descargarImagen(1L, 2L)).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
        assertThatThrownBy(() -> servicio.descargarImagen(3L, 2L)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> servicio.obtener(3L, 2L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void registraUnClicSoloSiElQrEstaActivo() {
        var qr = Qr.builder().codigo("abc").activo(true).clicsTotal(4).urlDestino("https://example.com").build();
        when(codigos.findByCodigo("abc")).thenReturn(Optional.of(qr));

        assertThat(servicio.redirigir("abc")).isEqualTo("https://example.com");
        assertThat(qr.getClicsTotal()).isEqualTo(5);

        qr.setActivo(false);
        assertThatThrownBy(() -> servicio.redirigir("abc")).isInstanceOf(BusinessException.class);
        assertThat(qr.getClicsTotal()).isEqualTo(5);
        verify(codigos).save(qr);
    }
}
