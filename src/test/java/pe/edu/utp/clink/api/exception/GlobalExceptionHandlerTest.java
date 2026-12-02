package pe.edu.utp.clink.api.exception;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import pe.edu.utp.clink.api.dto.request.RegistroRequest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void traduceUnRecursoInexistenteA404() {
        var respuesta = handler.handleNotFound(new ResourceNotFoundException("Recurso no encontrado"));

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(respuesta.getBody()).containsEntry("status", 404)
                .containsEntry("mensaje", "Recurso no encontrado");
    }

    @Test
    void traduceUnaReglaDeNegocioA400() {
        var respuesta = handler.handleBusiness(new BusinessException("Cupo agotado"));

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).containsEntry("mensaje", "Cupo agotado");
    }

    @Test
    void muestraLosErroresDeValidacionPorCampo() throws NoSuchMethodException {
        var resultado = new BeanPropertyBindingResult(new RegistroRequest(), "registro");
        resultado.rejectValue("email", "NotBlank", "Correo obligatorio");
        var metodo = pe.edu.utp.clink.api.controller.AuthController.class
                .getMethod("registrar", RegistroRequest.class);
        var error = new MethodArgumentNotValidException(new MethodParameter(metodo, 0), resultado);

        var respuesta = handler.handleValidation(error);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(respuesta.getBody()).containsEntry("detalle", Map.of("email", "Correo obligatorio"));
    }

    @Test
    void traduceUnErrorInesperadoA500() {
        var respuesta = handler.handleGeneral(new IllegalStateException("Error inesperado"));

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(respuesta.getBody()).containsEntry("status", 500);
    }
}
