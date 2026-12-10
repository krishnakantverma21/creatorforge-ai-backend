package com.creatorforge.ai;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai/scripts")
public class ScriptController {
    private final ScriptGenerationService scripts;

    public ScriptController(ScriptGenerationService scripts) {
        this.scripts = scripts;
    }

    @PostMapping("/generate")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.CREATED)
    public ScriptDtos.GenerateResponse generate(Authentication authentication,
                                                @Valid @RequestBody ScriptDtos.GenerateRequest request) {
        return scripts.generate(authentication.getName(), request);
    }
}
