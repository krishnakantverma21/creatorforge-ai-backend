
package com.creatorforge.project;

import com.creatorforge.user.UserRepository;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final ProjectRepository projects;
    private final UserRepository users;

    public ProjectController(
            ProjectRepository projects,
            UserRepository users
    ) {
        this.projects = projects;
        this.users = users;
    }

    // CREATE PROJECT
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDtos.ProjectResponse create(
            Authentication auth,
            @Valid @RequestBody ProjectDtos.CreateRequest req
    ) {
        var user = users.findByEmail(auth.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND)
                );

        Project project = new Project(
                user,
                req.title().trim(),
                req.projectType().trim().toUpperCase(),
                req.prompt()
        );

        return ProjectDtos.ProjectResponse.from(
                projects.save(project)
        );
    }

    // LIST, SEARCH AND FILTER PROJECTS
    @GetMapping
    public List<ProjectDtos.ProjectResponse> list(
            Authentication auth,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String projectType
    ) {
        String searchValue = (search == null || search.isBlank())
                ? null : search.trim();

        String typeValue = (projectType == null || projectType.isBlank())
                ? null : projectType.trim().toUpperCase();

        return projects.searchProjects(
                        auth.getName(),
                        searchValue,
                        typeValue
                )
                .stream()
                .map(ProjectDtos.ProjectResponse::from)
                .toList();
    }

    // GET SINGLE PROJECT
    @GetMapping("/{id}")
    public ProjectDtos.ProjectResponse get(
            Authentication auth,
            @PathVariable UUID id
    ) {
        return projects.findByIdAndUserEmail(id, auth.getName())
                .map(ProjectDtos.ProjectResponse::from)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Project not found"
                        )
                );
    }

    // UPDATE PROJECT
    @PutMapping("/{id}")
    public ProjectDtos.ProjectResponse update(
            Authentication auth,
            @PathVariable UUID id,
            @Valid @RequestBody ProjectDtos.UpdateRequest req
    ) {
        Project project = projects.findByIdAndUserEmail(
                id, auth.getName()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                )
        );

        project.updateDetails(
                req.title().trim(),
                req.prompt(),
                req.generatedContent()
        );

        return ProjectDtos.ProjectResponse.from(
                projects.save(project)
        );
    }

    // DELETE PROJECT
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            Authentication auth,
            @PathVariable UUID id
    ) {
        Project project = projects.findByIdAndUserEmail(
                id, auth.getName()
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found"
                )
        );

        projects.delete(project);
    }
}
