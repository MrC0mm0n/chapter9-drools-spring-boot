package com.example.scoring;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scoring")
public class ScoringController {

    private final ScoringFacade facade;

    public ScoringController(ScoringFacade facade) {
        this.facade = facade;
    }

    @PostMapping("/approval")
    public Map<String, Object> approval(@RequestBody Map<String, Object> inputs) {
        return Map.of("Approval", facade.approval(inputs));
    }

    @PostMapping("/evaluate")
    public Map<String, Object> evaluate(@RequestBody Map<String, Object> inputs) {
        return facade.score(inputs);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> badInput(IllegalArgumentException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setTitle("DMN input validation failed");
        return ResponseEntity.badRequest().body(pd);
    }
}
