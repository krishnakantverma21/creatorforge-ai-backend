
package com.creatorforge.project;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    List<Project> findAllByUserEmailOrderByUpdatedAtDesc(String email);

    Optional<Project> findByIdAndUserEmail(UUID id, String email);

    @Query("""
        SELECT p FROM Project p
        WHERE p.user.email = :email
        AND (
            :search IS NULL
            OR LOWER(p.title) LIKE LOWER(CONCAT('%', :search, '%'))
        )
        AND (
            :projectType IS NULL
            OR p.projectType = :projectType
        )
        ORDER BY p.updatedAt DESC
        """)
    List<Project> searchProjects(
            @Param("email") String email,
            @Param("search") String search,
            @Param("projectType") String projectType
    );
}
