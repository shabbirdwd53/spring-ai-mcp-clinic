package com.dailycodebuffer.clinic.mcp;

import io.modelcontextprotocol.spec.McpSchema.CompleteRequest;
import io.modelcontextprotocol.spec.McpSchema.GetPromptResult;
import io.modelcontextprotocol.spec.McpSchema.PromptMessage;
import io.modelcontextprotocol.spec.McpSchema.Role;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpComplete;
import org.springframework.ai.mcp.annotation.McpPrompt;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Prompts are reusable, parameterised templates the USER picks (they show up as slash commands).
 */
@Component
public class ClinicPrompts {

    private static final List<String> BRANCHES = List.of("Andheri", "Bandra", "Powai");

    @McpPrompt(name = "find-right-doctor", title = "Find the right doctor",
            description = "Describe your symptoms; get the right specialist and the earliest slot near you")
    public GetPromptResult findRightDoctor(
            @McpArg(name = "symptoms", description = "What's bothering you?", required = true) String symptoms,
            @McpArg(name = "branch", description = "Andheri, Bandra or Powai", required = false) String branch) {
        String text = """
                I have these symptoms: %s.
                1. Tell me which specialist at CityCare Clinics I should see, in one line, and why.
                2. Use find_earliest_slot for that specialty%s.
                3. Show me the slot and the fee, and ask if I want to book it. Don't book until I say yes.
                If this sounds like an emergency, tell me to call 108 instead.
                """.formatted(symptoms, branch == null || branch.isBlank() ? "" : " at the " + branch + " branch");
        return new GetPromptResult("Find the right doctor",
                List.of(new PromptMessage(Role.USER, new TextContent(text))));
    }

    @McpPrompt(name = "daily-schedule", title = "Doctor's day (receptionist)",
            description = "Receptionist: a short briefing of one doctor's appointments for a day")
    public GetPromptResult dailySchedule(
            @McpArg(name = "doctorId", description = "Doctor id, e.g. dr-shaikh", required = true) String doctorId,
            @McpArg(name = "date", description = "today, tomorrow or YYYY-MM-DD", required = false) String date) {
        String text = """
                You are the front-desk assistant at CityCare Clinics.
                Call doctor_schedule for %s on %s, then write a briefing for the doctor:
                - a table of time, patient and reason
                - how many free slots are left (use available_slots)
                - anything to prepare, based on the reasons for the visits.
                Keep it under 120 words.
                """.formatted(doctorId, date == null || date.isBlank() ? "today" : date);
        return new GetPromptResult("Doctor's day",
                List.of(new PromptMessage(Role.USER, new TextContent(text))));
    }

    /** Autocomplete the 'branch' argument of the find-right-doctor prompt. */
    @McpComplete(prompt = "find-right-doctor")
    public List<String> completeBranch(CompleteRequest.CompleteArgument argument) {
        if (!"branch".equals(argument.name())) {
            return List.of();
        }
        return BRANCHES.stream()
                .filter(b -> b.toLowerCase().startsWith(argument.value().toLowerCase()))
                .toList();
    }
}
