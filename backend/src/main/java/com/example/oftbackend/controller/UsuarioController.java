package com.example.oftbackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios", description = "Gestión de usuarios y roles clínicos")
@CrossOrigin(origins = "*")
public class UsuarioController {

    private final InsforgeProxyController proxy;

    public UsuarioController(InsforgeProxyController proxy) {
        this.proxy = proxy;
    }

    @GetMapping
    @Operation(summary = "Listar usuarios remotos")
    public List<Map<String, Object>> listar() {
        return proxy.usuarios();
    }

    @PostMapping
    @Operation(summary = "Crear usuario remoto")
    public Map<String, Object> crear(@RequestBody Map<String, Object> usuario) {
        return proxy.crearUsuario(usuario);
    }
}
