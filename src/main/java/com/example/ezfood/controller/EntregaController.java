package com.example.ezfood.controller;

import com.example.ezfood.dto.*;
import com.example.ezfood.service.EntregaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/entregas")
public class EntregaController {

    private final EntregaService entregaService;

    public EntregaController(EntregaService entregaService) {
        this.entregaService = entregaService;
    }

    @PostMapping
    public ResponseEntity<EntregaResponseDTO> cadastrar(@Valid @RequestBody EntregaRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(entregaService.cadastrar(dados));
    }

    @GetMapping
    public ResponseEntity<List<EntregaResponseDTO>> listarTodos() {
        return ResponseEntity.ok(entregaService.listarTodos());
    }

    @GetMapping("/disponiveis")
    public ResponseEntity<List<EntregaResponseDTO>> listarDisponiveis() {
        return ResponseEntity.ok(entregaService.listarDisponiveis());
    }

    // Ex.: GET /entregas/estimativa?restauranteId=1&latitude=-23.58&longitude=-46.65
    @GetMapping("/estimativa")
    public ResponseEntity<RotaResponseDTO> estimar(@Valid @ModelAttribute EstimativaEntregaRequestDTO dados) {
        return ResponseEntity.ok(entregaService.estimar(dados));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EntregaResponseDTO> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(entregaService.buscarPorId(id));
    }

    @GetMapping("/{id}/rota")
    public ResponseEntity<RotaResponseDTO> rota(@PathVariable Long id) {
        return ResponseEntity.ok(entregaService.rotaDaEntrega(id));
    }

    @PatchMapping("/{id}/aceitar")
    public ResponseEntity<EntregaResponseDTO> aceitar(@PathVariable Long id,
                                                      @Valid @RequestBody AceitarEntregaRequestDTO dados) {
        return ResponseEntity.ok(entregaService.aceitar(id, dados));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<EntregaResponseDTO> atualizarStatus(@PathVariable Long id,
                                                              @Valid @RequestBody StatusEntregaRequestDTO dados) {
        return ResponseEntity.ok(entregaService.atualizarStatus(id, dados));
    }
}
