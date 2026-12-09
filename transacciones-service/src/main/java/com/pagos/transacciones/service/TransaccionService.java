package com.pagos.transacciones.service;

import com.pagos.transacciones.domain.EstadoTransaccion;
import com.pagos.transacciones.domain.Transaccion;
import com.pagos.transacciones.exception.EstadoTransaccionInvalidoException;
import com.pagos.transacciones.exception.PlazoReversionExpiradoException;
import com.pagos.transacciones.exception.TransaccionNoEncontradaException;
import com.pagos.transacciones.repository.TransaccionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class TransaccionService {

    static final Duration PLAZO_REVERSION = Duration.ofHours(24);

    private final TransaccionRepository transaccionRepository;
    private final Clock clock;

    public TransaccionService(TransaccionRepository transaccionRepository, Clock clock) {
        this.transaccionRepository = transaccionRepository;
        this.clock = clock;
    }

    @Transactional
    public void reversar(Long id) {
        Transaccion transaccion = transaccionRepository.findById(id)
                .orElseThrow(() -> new TransaccionNoEncontradaException(id));

        if (transaccion.getEstado() != EstadoTransaccion.APROBADA) {
            throw new EstadoTransaccionInvalidoException(id, transaccion.getEstado());
        }

        LocalDateTime fechaLimite = transaccion.getFechaCreacion().plus(PLAZO_REVERSION);
        if (LocalDateTime.now(clock).isAfter(fechaLimite)) {
            throw new PlazoReversionExpiradoException(id, fechaLimite);
        }

        transaccion.setEstado(EstadoTransaccion.REVERSADA);
        transaccionRepository.saveAndFlush(transaccion);
    }
}
