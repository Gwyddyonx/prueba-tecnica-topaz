package com.pagos.transacciones.controller;

import com.pagos.transacciones.service.TransaccionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/transacciones")
public class TransaccionController {

    private final TransaccionService transaccionService;

    public TransaccionController(TransaccionService transaccionService) {
        this.transaccionService = transaccionService;
    }

    @PatchMapping("/{id}/reversar")
    public ResponseEntity<Void> reversar(@PathVariable Long id) {
        transaccionService.reversar(id);
        return ResponseEntity.noContent().build();
    }
}
