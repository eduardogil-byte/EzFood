package com.example.ezfood.controller;

import com.example.ezfood.dto.EntregaResponseDTO;
import com.example.ezfood.dto.RestauranteRequestDTO;
import com.example.ezfood.dto.RestauranteResponseDTO;
import com.example.ezfood.service.EntregaService;
import com.example.ezfood.service.RestauranteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/restaurantes")
public class RestauranteController {

    private final RestauranteService restauranteService;
    private final EntregaService entregaService;

    public RestauranteController(RestauranteService restauranteService, EntregaService entregaService) {
        this.restauranteService = restauranteService;
        this.entregaService = entregaService;
    }

    @PostMapping
    public ResponseEntity<RestauranteResponseDTO> cadastrar(@Valid @RequestBody RestauranteRequestDTO dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(restauranteService.cadastrar(dados));
    }

    @GetMapping
    public ResponseEntity<List<RestauranteResponseDTO>> listarTodos() {
        return ResponseEntity.ok(restauranteService.listarTodos());
    }

    @GetMapping("/busca")
    public ResponseEntity<List<RestauranteResponseDTO>> buscarPorNome(@RequestParam String nome) {
        return ResponseEntity.ok(restauranteService.buscarPorNome(nome));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RestauranteResponseDTO> buscarPorId(@PathVariable Long id) {
        return ResponseEntity.ok(restauranteService.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RestauranteResponseDTO> atualizar(@PathVariable Long id,
                                                            @Valid @RequestBody RestauranteRequestDTO dados) {
        return ResponseEntity.ok(restauranteService.atualizar(id, dados));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        restauranteService.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/entregas")
    public ResponseEntity<List<EntregaResponseDTO>> listarEntregas(@PathVariable Long id) {
        return ResponseEntity.ok(entregaService.listarPorRestaurante(id));
    }
}
