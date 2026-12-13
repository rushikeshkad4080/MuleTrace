package com.muledetection.controller;

import com.muledetection.dto.GraphDTO;
import com.muledetection.service.GraphService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// The overview asks for a small network. The investigation screen can ask for more accounts or
// start at one account and follow its links a set number of steps.
@RestController
@RequestMapping("/api/graph")
public class GraphController {

    private final GraphService graphService;

    public GraphController(GraphService graphService) {
        this.graphService = graphService;
    }

    @GetMapping
    public ResponseEntity<GraphDTO> getGlobalGraph(@RequestParam(value = "maxNodes", required = false) Integer maxNodes) {
        GraphDTO dto = graphService.getGlobalGraph(maxNodes);
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/account/{accountId}")
    public ResponseEntity<GraphDTO> getAccountNetwork(
            @PathVariable String accountId,
            @RequestParam(value = "hops", required = false) Integer hops) {
        GraphDTO dto = graphService.getAccountEgoNetwork(accountId, hops);
        return ResponseEntity.ok(dto);
    }
}
