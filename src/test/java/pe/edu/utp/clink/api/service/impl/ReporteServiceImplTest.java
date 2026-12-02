package pe.edu.utp.clink.api.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.utp.clink.api.entity.*;
import pe.edu.utp.clink.api.exception.*;
import pe.edu.utp.clink.api.repository.*;

import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReporteServiceImplTest {
    @Mock UsuarioRepository usuarios;
    @Mock EnlaceRepository enlaces;
    @InjectMocks ReporteServiceImpl servicio;

    @Test
    void exportaLosDatosDeLosEnlacesAUnExcelLegible() throws Exception {
        var usuario = Usuario.builder().plan(Plan.builder().permiteExportar(true).build()).build();
        var enlace = Enlace.builder().id(10L).urlOriginal("https://example.com")
                .urlCorta("https://example.com/abc").clicsTotal(7).clicsMovil(4).clicsDesktop(3)
                .estado("ACTIVO").fechaCreacion(LocalDateTime.of(2026, 12, 1, 9, 30)).build();
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(enlaces.listarActivosPorUsuario(1L)).thenReturn(List.of(enlace));

        var archivo = servicio.exportarExcel(1L);

        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(archivo))) {
            var hoja = libro.getSheet("Enlaces");
            assertThat(hoja.getLastRowNum()).isEqualTo(1);
            assertThat(hoja.getRow(0).getCell(2).getStringCellValue()).isEqualTo("URL Original");
            var fila = hoja.getRow(1);
            assertThat(fila.getCell(0).getNumericCellValue()).isEqualTo(10);
            assertThat(fila.getCell(1).getStringCellValue()).isEmpty();
            assertThat(fila.getCell(2).getStringCellValue()).isEqualTo("https://example.com");
            assertThat(fila.getCell(4).getNumericCellValue()).isEqualTo(7);
            assertThat(fila.getCell(8).getStringCellValue()).isEqualTo("2026-12-01T09:30");
        }
    }

    @Test
    void rechazaLaExportacionSiElPlanNoLaPermite() {
        var usuario = Usuario.builder().plan(Plan.builder().permiteExportar(false).build()).build();
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> servicio.exportarExcel(1L)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(enlaces);
    }
}
