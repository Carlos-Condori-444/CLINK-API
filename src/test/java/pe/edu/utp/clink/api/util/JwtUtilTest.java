package pe.edu.utp.clink.api.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilTest {
    private final JwtUtil jwt = new JwtUtil();

    @BeforeEach
    void configuraClaveDePrueba() {
        ReflectionTestUtils.setField(jwt, "secret", "clave-de-prueba-jwt-32-bytes-minimo");
        ReflectionTestUtils.setField(jwt, "expiration", 60_000L);
    }

    @Test
    void conservaCorreoYRolEnUnTokenValido() {
        String token = jwt.generarToken("usuario@example.com", "USER");

        assertThat(jwt.esValido(token)).isTrue();
        assertThat(jwt.extraerEmail(token)).isEqualTo("usuario@example.com");
        assertThat(jwt.extraerRol(token)).isEqualTo("USER");
    }

    @Test
    void rechazaUnTokenVencido() {
        ReflectionTestUtils.setField(jwt, "expiration", -60_000L);

        assertThat(jwt.esValido(jwt.generarToken("usuario@example.com", "USER"))).isFalse();
    }

    @Test
    void rechazaUnTokenFirmadoConOtraClaveYUnTokenMalformado() {
        String token = jwt.generarToken("usuario@example.com", "USER");
        ReflectionTestUtils.setField(jwt, "secret", "otra-clave-de-prueba-jwt-32-bytes-minimo");

        assertThat(jwt.esValido(token)).isFalse();
        assertThat(jwt.esValido("texto-sin-formato-jwt")).isFalse();
    }
}
