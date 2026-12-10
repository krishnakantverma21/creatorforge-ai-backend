package com.creatorforge.ai;

import com.creatorforge.project.Project;
import com.creatorforge.project.ProjectRepository;
import com.creatorforge.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class GeneratedScriptStore {
    private final ProjectRepository projects;
    private final UserRepository users;

    public GeneratedScriptStore(ProjectRepository projects, UserRepository users) {
        this.projects = projects;
        this.users = users;
    }

    @Transactional
    public SavedScript save(String email, ScriptDtos.GenerateRequest request, String script) {
        var user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        String title = request.topic().trim();
        if (title.length() > 120) title = title.substring(0, 120);
        String prompt = "Platform: " + request.platform() + "\nDuration seconds: " + request.durationSeconds()
                + "\nLanguage: " + request.language() + "\nTone: " + request.tone()
                + "\nAudience: " + (request.targetAudience() == null ? "General" : request.targetAudience())
                + "\nKey points: " + (request.keyPoints() == null ? "None" : request.keyPoints())
                + "\nTopic: " + request.topic();
        Project project = projects.save(new Project(user, title, "AI_SCRIPT", prompt, script));
        return new SavedScript(project.getId(), project.getTitle(), project.getCreatedAt());
    }

    public record SavedScript(java.util.UUID id, String title, Instant createdAt) {}
}
