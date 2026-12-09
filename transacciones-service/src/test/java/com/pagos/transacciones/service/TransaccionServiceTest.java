package com.pagos.transacciones.service;

import com.pagos.transacciones.domain.EstadoTransaccion;
import com.pagos.transacciones.domain.Transaccion;
import com.pagos.transacciones.exception.EstadoTransaccionInvalidoException;
import com.pagos.transacciones.exception.PlazoReversionExpiradoException;
import com.pagos.transacciones.exception.TransaccionNoEncontradaException;
import com.pagos.transacciones.repository.TransaccionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransaccionServiceTest {

    private static final Long ID = 1L;
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 9, 12, 0, 0);

    @Mock
    private TransaccionRepository transaccionRepository;

    private TransaccionService transaccionService;

    @BeforeEach
    void setUp() {
        ZoneId zona = ZoneOffset.UTC;
        Clock clock = Clock.fixed(AHORA.atZone(zona).toInstant(), zona);
        transaccionService = new TransaccionService(transaccionRepository, clock);
    }

    @Test
    void reversaTransaccionAprobadaDentroDeLas24Horas() {
        Transaccion transaccion = transaccion(EstadoTransaccion.APROBADA, AHORA.minusHours(23).minusMinutes(59));
        when(transaccionRepository.findById(ID)).thenReturn(Optional.of(transaccion));

        transaccionService.reversar(ID);

        assertThat(transaccion.getEstado()).isEqualTo(EstadoTransaccion.REVERSADA);
        verify(transaccionRepository).saveAndFlush(transaccion);
    }

    @Test
    void reversaTransaccionCreadaExactamente24HorasAntes() {
        Transaccion transaccion = transaccion(EstadoTransaccion.APROBADA, AHORA.minusHours(24));
        when(transaccionRepository.findById(ID)).thenReturn(Optional.of(transaccion));

        transaccionService.reversar(ID);

        assertThat(transaccion.getEstado()).isEqualTo(EstadoTransaccion.REVERSADA);
        verify(transaccionRepository).saveAndFlush(transaccion);
    }

    @Test
    void rechazaReversionCuandoSuperaLas24Horas() {
        Transaccion transaccion = transaccion(EstadoTransaccion.APROBADA, AHORA.minusHours(24).minusSeconds(1));
        when(transaccionRepository.findById(ID)).thenReturn(Optional.of(transaccion));

        assertThatThrownBy(() -> transaccionService.reversar(ID))
                .isInstanceOf(PlazoReversionExpiradoException.class)
                .hasMessageContaining("24 horas");

        assertThat(transaccion.getEstado()).isEqualTo(EstadoTransaccion.APROBADA);
        verify(transaccionRepository, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTransaccion.class, names = "APROBADA", mode = EnumSource.Mode.EXCLUDE)
    void rechazaReversionCuandoElEstadoNoEsAprobada(EstadoTransaccion estado) {
        Transaccion transaccion = transaccion(estado, AHORA.minusHours(1));
        when(transaccionRepository.findById(ID)).thenReturn(Optional.of(transaccion));

        assertThatThrownBy(() -> transaccionService.reversar(ID))
                .isInstanceOf(EstadoTransaccionInvalidoException.class)
                .hasMessageContaining(estado.name());

        assertThat(transaccion.getEstado()).isEqualTo(estado);
        verify(transaccionRepository, never()).saveAndFlush(any());
    }

    @Test
    void validaElEstadoAntesQueElPlazo() {
        Transaccion transaccion = transaccion(EstadoTransaccion.REVERSADA, AHORA.minusDays(3));
        when(transaccionRepository.findById(ID)).thenReturn(Optional.of(transaccion));

        assertThatThrownBy(() -> transaccionService.reversar(ID))
                .isInstanceOf(EstadoTransaccionInvalidoException.class);
    }

    @Test
    void lanzaExcepcionCuandoLaTransaccionNoExiste() {
        when(transaccionRepository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transaccionService.reversar(ID))
                .isInstanceOf(TransaccionNoEncontradaException.class);

        verify(transaccionRepository, never()).saveAndFlush(any());
    }

    @Test
    void propagaElConflictoDeBloqueoOptimista() {
        Transaccion transaccion = transaccion(EstadoTransaccion.APROBADA, AHORA.minusHours(1));
        when(transaccionRepository.findById(ID)).thenReturn(Optional.of(transaccion));
        when(transaccionRepository.saveAndFlush(transaccion))
                .thenThrow(new ObjectOptimisticLockingFailureException(Transaccion.class, ID));

        assertThatThrownBy(() -> transaccionService.reversar(ID))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    private Transaccion transaccion(EstadoTransaccion estado, LocalDateTime fechaCreacion) {
        Transaccion transaccion = new Transaccion(new BigDecimal("150000.00"), estado, fechaCreacion);
        transaccion.setId(ID);
        transaccion.setVersion(0L);
        return transaccion;
    }
}
