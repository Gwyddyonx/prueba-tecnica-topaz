package com.pagos.transacciones.integration;

import com.pagos.transacciones.domain.EstadoTransaccion;
import com.pagos.transacciones.domain.Transaccion;
import com.pagos.transacciones.repository.TransaccionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ReversionTransaccionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TransaccionRepository transaccionRepository;

    @AfterEach
    void limpiar() {
        transaccionRepository.deleteAll();
    }

    @Test
    void reversaYPersisteElNuevoEstado() throws Exception {
        Transaccion transaccion = guardar(EstadoTransaccion.APROBADA, LocalDateTime.now().minusHours(2));

        mockMvc.perform(patch("/transacciones/{id}/reversar", transaccion.getId()))
                .andExpect(status().isNoContent());

        Transaccion persistida = transaccionRepository.findById(transaccion.getId()).orElseThrow();
        assertThat(persistida.getEstado()).isEqualTo(EstadoTransaccion.REVERSADA);
        assertThat(persistida.getVersion()).isEqualTo(transaccion.getVersion() + 1);
    }

    @Test
    void respondeConflictAlReversarDosVeces() throws Exception {
        Transaccion transaccion = guardar(EstadoTransaccion.APROBADA, LocalDateTime.now().minusHours(2));

        mockMvc.perform(patch("/transacciones/{id}/reversar", transaccion.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(patch("/transacciones/{id}/reversar", transaccion.getId()))
                .andExpect(status().isConflict());
    }

    @Test
    void respondeUnprocessableEntityFueraDelPlazo() throws Exception {
        Transaccion transaccion = guardar(EstadoTransaccion.APROBADA, LocalDateTime.now().minusHours(25));

        mockMvc.perform(patch("/transacciones/{id}/reversar", transaccion.getId()))
                .andExpect(status().isUnprocessableEntity());

        assertThat(transaccionRepository.findById(transaccion.getId()).orElseThrow().getEstado())
                .isEqualTo(EstadoTransaccion.APROBADA);
    }

    @Test
    void respondeNotFoundParaTransaccionInexistente() throws Exception {
        mockMvc.perform(patch("/transacciones/{id}/reversar", 999_999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void elCampoVersionDetectaEscriturasSobreUnaCopiaDesactualizada() {
        Transaccion transaccion = guardar(EstadoTransaccion.APROBADA, LocalDateTime.now().minusHours(2));
        Transaccion copiaA = transaccionRepository.findById(transaccion.getId()).orElseThrow();
        Transaccion copiaB = transaccionRepository.findById(transaccion.getId()).orElseThrow();

        copiaA.setEstado(EstadoTransaccion.REVERSADA);
        transaccionRepository.saveAndFlush(copiaA);

        copiaB.setEstado(EstadoTransaccion.REVERSADA);
        assertThatThrownBy(() -> transaccionRepository.saveAndFlush(copiaB))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void solicitudesSimultaneasSoloPermitenUnaReversionExitosa() throws Exception {
        int solicitudes = 8;
        Transaccion transaccion = guardar(EstadoTransaccion.APROBADA, LocalDateTime.now().minusHours(2));
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(solicitudes);

        try {
            List<Future<Integer>> resultados = new ArrayList<>();
            for (int i = 0; i < solicitudes; i++) {
                Callable<Integer> tarea = () -> {
                    largada.await();
                    return mockMvc.perform(patch("/transacciones/{id}/reversar", transaccion.getId()))
                            .andReturn().getResponse().getStatus();
                };
                resultados.add(executor.submit(tarea));
            }
            largada.countDown();

            List<Integer> estados = new ArrayList<>();
            for (Future<Integer> resultado : resultados) {
                estados.add(resultado.get());
            }

            assertThat(estados).filteredOn(s -> s == 204).hasSize(1);
            assertThat(estados).filteredOn(s -> s == 409).hasSize(solicitudes - 1);
        } finally {
            executor.shutdownNow();
        }

        Transaccion persistida = transaccionRepository.findById(transaccion.getId()).orElseThrow();
        assertThat(persistida.getEstado()).isEqualTo(EstadoTransaccion.REVERSADA);
        assertThat(persistida.getVersion()).isEqualTo(transaccion.getVersion() + 1);
    }

    private Transaccion guardar(EstadoTransaccion estado, LocalDateTime fechaCreacion) {
        return transaccionRepository.save(new Transaccion(new BigDecimal("150000.00"), estado, fechaCreacion));
    }
}
