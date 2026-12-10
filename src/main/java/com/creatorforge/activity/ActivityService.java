
package com.creatorforge.activity;

import com.creatorforge.credits.CreditTransaction;
import com.creatorforge.credits.CreditTransactionRepository;
import com.creatorforge.project.Project;
import com.creatorforge.project.ProjectRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ActivityService {

    private final ProjectRepository projects;
    private final CreditTransactionRepository transactions;

    public ActivityService(
            ProjectRepository projects,
            CreditTransactionRepository transactions
    ) {
        this.projects = projects;
        this.transactions = transactions;
    }

    @Transactional(readOnly = true)
    public List<ActivityDtos.ActivityResponse> getRecentActivity(
            String email,
            int requestedLimit
    ) {
        int limit = Math.max(1, Math.min(requestedLimit, 50));

        List<ActivityDtos.ActivityResponse> activities =
                new ArrayList<>();

        // Project activities
        List<Project> userProjects =
                projects.findAllByUserEmailOrderByUpdatedAtDesc(email);

        for (Project project : userProjects) {

            boolean isScript =
                    "AI_SCRIPT".equalsIgnoreCase(project.getProjectType());

            boolean wasUpdated =
                    project.getUpdatedAt() != null
                    && project.getCreatedAt() != null
                    && project.getUpdatedAt().isAfter(project.getCreatedAt());

            String type;
            String title;
            String description;
            Instant activityTime;

            if (wasUpdated) {
                type = "PROJECT_UPDATED";
                title = "Project updated";
                description = "Your project \"" +
                        project.getTitle() + "\" was updated.";
                activityTime = project.getUpdatedAt();

            } else if (isScript) {
                type = "SCRIPT_GENERATED";
                title = "Script generated";
                description = "Your AI script \"" +
                        project.getTitle() +
                        "\" was generated successfully.";
                activityTime = project.getCreatedAt();

            } else {
                type = "PROJECT_CREATED";
                title = "Project created";
                description = "Your project \"" +
                        project.getTitle() +
                        "\" was saved successfully.";
                activityTime = project.getCreatedAt();
            }

            activities.add(
                    new ActivityDtos.ActivityResponse(
                            type,
                            title,
                            description,
                            null,
                            project.getId(),
                            activityTime
                    )
            );
        }

        // Credit transaction activities
        List<CreditTransaction> userTransactions =
                transactions.findAllByWallet_User_EmailOrderByCreatedAtDesc(
                        email
                );

        for (CreditTransaction transaction : userTransactions) {

            String transactionType =
                    transaction.getTransactionType();

            String title;
            String type;

            if ("DEBIT".equalsIgnoreCase(transactionType)) {
                title = "Credits deducted";
                type = "CREDIT_DEBIT";

            } else if ("REFUND".equalsIgnoreCase(transactionType)) {
                title = "Credits refunded";
                type = "CREDIT_REFUND";

            } else {
                title = "Credits updated";
                type = "CREDIT_UPDATED";
            }

            activities.add(
                    new ActivityDtos.ActivityResponse(
                            type,
                            title,
                            transaction.getDescription(),
                            transaction.getAmount(),
                            null,
                            transaction.getCreatedAt()
                    )
            );
        }

        // Newest activities first
        activities.sort(
                Comparator.comparing(
                        ActivityDtos.ActivityResponse::createdAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
        );

        return activities.stream()
                .limit(limit)
                .toList();
    }
}
