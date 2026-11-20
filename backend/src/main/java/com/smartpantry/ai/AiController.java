package com.smartpantry.ai;

import java.util.HashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.smartpantry.ai.AiService.Classification;
import com.smartpantry.ai.AiService.NutritionEstimate;
import com.smartpantry.common.QuantityUnit;
import com.smartpantry.common.UserClock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    public record ClassifyRequest(@NotBlank @Size(max = 100) String name) {
    }

    private final AiService ai;
    private final UserClock clock;

    public AiController(AiService ai, UserClock clock) {
        this.ai = ai;
        this.clock = clock;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> m = new HashMap<>();
        m.put("llmEnabled", ai.llmEnabled());
        m.put("model", ai.model());
        return m;
    }

    /** Suggests category, storage location and expiry for an item name. The user decides. */
    @PostMapping("/classify")
    public Classification classify(@Valid @RequestBody ClassifyRequest req) {
        return ai.classify(req.name(), clock.today());
    }

    @GetMapping("/nutrition")
    public NutritionEstimate nutrition(@RequestParam @NotBlank @Size(max = 100) String name,
            @RequestParam @DecimalMin("0.01") double quantity, @RequestParam QuantityUnit unit) {
        return ai.estimateNutrition(name, quantity, unit);
    }
}
