package com.example.oftbackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/atenciones")
@Tag(name = "Atenciones", description = "Registro y consulta de atenciones clínicas")
@CrossOrigin(origins = "*")
public class AtencionController {

    private final InsforgeProxyController proxy;

    public AtencionController(InsforgeProxyController proxy) {
        this.proxy = proxy;
    }

    @GetMapping
    @Operation(summary = "Listar atenciones remotas")
    public List<Map<String, Object>> listar() {
        return proxy.atenciones();
    }

    @PostMapping
    @Operation(summary = "Crear atención clínica")
    public Map<String, Object> crear(@RequestBody Map<String, Object> atencion) {
        return proxy.crearAtencion(atencion);
    }
}
