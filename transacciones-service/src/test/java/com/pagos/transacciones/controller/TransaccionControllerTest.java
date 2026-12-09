package com.pagos.transacciones.controller;

import com.pagos.transacciones.domain.EstadoTransaccion;
import com.pagos.transacciones.domain.Transaccion;
import com.pagos.transacciones.exception.EstadoTransaccionInvalidoException;
import com.pagos.transacciones.exception.PlazoReversionExpiradoException;
import com.pagos.transacciones.exception.TransaccionNoEncontradaException;
import com.pagos.transacciones.service.TransaccionService;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransaccionController.class)
class TransaccionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransaccionService transaccionService;

    @Test
    void respondeNoContentCuandoLaReversionEsExitosa() throws Exception {
        mockMvc.perform(patch("/transacciones/1/reversar"))
                .andExpect(status().isNoContent());

        verify(transaccionService).reversar(1L);
    }

    @Test
    void respondeNotFoundCuandoLaTransaccionNoExiste() throws Exception {
        doThrow(new TransaccionNoEncontradaException(1L)).when(transaccionService).reversar(1L);

        mockMvc.perform(patch("/transacciones/1/reversar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("No existe la transaccion con id 1"));
    }

    @Test
    void respondeConflictCuandoElEstadoNoEsAprobada() throws Exception {
        doThrow(new EstadoTransaccionInvalidoException(1L, EstadoTransaccion.RECHAZADA))
                .when(transaccionService).reversar(1L);

        mockMvc.perform(patch("/transacciones/1/reversar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Estado de transaccion invalido"))
                .andExpect(jsonPath("$.detail").value(containsString("RECHAZADA")));
    }

    @Test
    void respondeUnprocessableEntityCuandoVencioElPlazo() throws Exception {
        doThrow(new PlazoReversionExpiradoException(1L, LocalDateTime.of(2026, 12, 8, 10, 0)))
                .when(transaccionService).reversar(1L);

        mockMvc.perform(patch("/transacciones/1/reversar"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Plazo de reversion expirado"))
                .andExpect(jsonPath("$.detail").value(containsString("24 horas")));
    }

    @Test
    void respondeConflictCuandoSpringDetectaModificacionConcurrente() throws Exception {
        doThrow(new ObjectOptimisticLockingFailureException(Transaccion.class, 1L))
                .when(transaccionService).reversar(1L);

        mockMvc.perform(patch("/transacciones/1/reversar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Modificacion concurrente"))
                .andExpect(jsonPath("$.detail").value(containsString("modificada concurrentemente")));
    }

    @Test
    void respondeConflictCuandoJpaLanzaOptimisticLockException() throws Exception {
        doThrow(new OptimisticLockException("conflicto")).when(transaccionService).reversar(1L);

        mockMvc.perform(patch("/transacciones/1/reversar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("modificada concurrentemente")));
    }
}
