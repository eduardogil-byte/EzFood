package com.example.ezfood.controller;

import com.example.ezfood.dto.*;
import com.example.ezfood.service.EntregaService;
import com.example.ezfood.service.MotoboyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/motoboys")
public class MotoboyController {

    private final MotoboyService motoboyService;
    private final EntregaService entregaService;

    public MotoboyController(MotoboyService motoboyService, EntregaService entregaService) {
        this.motoboyService = motoboyService;
        this.entregaService = entregaService;
    }

    @PostMapping
    public ResponseEntity<MotoboyResponseDTO> cadastrar(@Valid @RequestBody MotoboyRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(motoboyService.cadastrar(dados));
    }

    @GetMapping
    public ResponseEntity<List<MotoboyResponseDTO>> listarTodos() {
        return ResponseEntity.ok(motoboyService.listarTodos());
    }

    @GetMapping("/busca")
    public ResponseEntity<List<MotoboyResponseDTO>> buscarPorNome(@RequestParam String nome) {
        return ResponseEntity.ok(motoboyService.buscarPorNome(nome));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MotoboyResponseDTO> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(motoboyService.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MotoboyResponseDTO> atualizar(@PathVariable Long id,
                                                        @Valid @RequestBody MotoboyRequestDTO dados) {
        return ResponseEntity.ok(motoboyService.atualizar(id, dados));
    }

    @PatchMapping("/{id}/disponibilidade")
    public ResponseEntity<MotoboyResponseDTO> atualizarDisponibilidade(@PathVariable Long id,
                                                                       @Valid @RequestBody DisponibilidadeRequestDTO dados) {
        return ResponseEntity.ok(motoboyService.atualizarDisponibilidade(id, dados));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        motoboyService.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/entregas")
    public ResponseEntity<List<EntregaResponseDTO>> listarEntregas(@PathVariable Long id) {
        return ResponseEntity.ok(entregaService.listarPorMotoboy(id));
    }
}
