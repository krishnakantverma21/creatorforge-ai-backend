
package com.creatorforge.ai;

import com.creatorforge.credits.CreditService;
import com.creatorforge.notification.NotificationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ScriptGenerationService {

    private static final Logger logger =
            LoggerFactory.getLogger(ScriptGenerationService.class);

    private final OllamaScriptClient aiClient;
    private final CreditService credits;
    private final GeneratedScriptStore store;
    private final NotificationService notificationService;
    private final long generationCost;

    public ScriptGenerationService(
            OllamaScriptClient aiClient,
            CreditService credits,
            GeneratedScriptStore store,
            NotificationService notificationService,
            @Value("${app.credits.script-generation-cost}") long generationCost) {

        this.aiClient = aiClient;
        this.credits = credits;
        this.store = store;
        this.notificationService = notificationService;
        this.generationCost = generationCost;
    }

    // =====================================
    // GENERATE AI SCRIPT
    // =====================================

    public ScriptDtos.GenerateResponse generate(
            String email,
            ScriptDtos.GenerateRequest request) {

        // Deduct credits before generation
        credits.debit(
                email,
                generationCost,
                "AI script generation"
        );

        String instructions =
                "You are CreatorForge AI, an expert social-video scriptwriter. "
                + "Create original, engaging scripts tailored to the requested platform, "
                + "duration, language and tone. "
                + "Do not invent factual claims. If facts are uncertain, phrase cautiously. "
                + "Return a ready-to-record script with a strong opening hook, "
                + "clear spoken narration, visual or editing cues in brackets, "
                + "a satisfying ending and a natural call to action. "
                + "Also include 3 title options, a short description and relevant hashtags. "
                + "Respect the requested duration.";

        String prompt = "Create a video script using these settings:\n"
                + "Topic: " + request.topic().trim() + "\n"
                + "Platform: " + request.platform() + "\n"
                + "Target duration: " + request.durationSeconds() + " seconds\n"
                + "Language: " + request.language() + "\n"
                + "Tone: " + request.tone() + "\n"
                + "Target audience: "
                + (request.targetAudience() == null
                    || request.targetAudience().isBlank()
                    ? "General audience" : request.targetAudience()) + "\n"
                + "Key points: "
                + (request.keyPoints() == null
                    || request.keyPoints().isBlank()
                    ? "Choose the most useful points" : request.keyPoints());

        final String script;
        final GeneratedScriptStore.SavedScript saved;

        try {

            // Generate script using Ollama
            script = aiClient.generate(instructions, prompt);

            // Save generated script
            saved = store.save(email, request, script);

        } catch (RuntimeException ex) {

            // Refund credits if generation or saving fails
            credits.refund(
                    email,
                    generationCost,
                    "Refund: AI script generation failed"
            );

            throw ex;
        }

        // =====================================
        // CREATE AUTOMATIC NOTIFICATION
        // =====================================

        try {

            notificationService.createNotification(
                    email,
                    "Script generated successfully",
                    "Your script for \"" + request.topic().trim()
                            + "\" is ready.",
                    "SCRIPT_GENERATED"
            );

        } catch (RuntimeException ex) {

            // Notification failure must not affect
            // successful script generation.

            logger.error(
                    "Unable to create script generation notification for user: {}",
                    email,
                    ex
            );
        }

        // Get remaining credits
        long remaining = credits.balance(email);

        return new ScriptDtos.GenerateResponse(
                saved.id(),
                saved.title(),
                request.platform(),
                script,
                generationCost,
                remaining,
                saved.createdAt()
        );
    }
}
