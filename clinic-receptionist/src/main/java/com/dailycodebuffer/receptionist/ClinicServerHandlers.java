package com.dailycodebuffer.receptionist;

import io.modelcontextprotocol.spec.McpSchema.ElicitFormRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.LoggingMessageNotification;
import io.modelcontextprotocol.spec.McpSchema.ProgressNotification;
import org.springframework.ai.mcp.annotation.McpElicitation;
import org.springframework.ai.mcp.annotation.McpLogging;
import org.springframework.ai.mcp.annotation.McpProgress;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Things the SERVER can send to the CLIENT while a tool is running.
 * "clinic" is the connection name from application.yml.
 */
@Component
public class ClinicServerHandlers {

    /** The server needs input from the human. We show a little form in the terminal. */
    @McpElicitation(clients = "clinic")
    public ElicitResult onElicitation(ElicitRequest request) {
        System.out.println("\n" + Console.YELLOW + "┌─ The clinic server is asking you ─────────────" + Console.RESET);
        System.out.println(Console.YELLOW + "│ " + Console.RESET + request.message());

        Map<String, Object> answers = new LinkedHashMap<>();
        if (request instanceof ElicitFormRequest form) {
            @SuppressWarnings("unchecked")
            var properties = (Map<String, Object>) form.requestedSchema().get("properties");
            for (String field : properties.keySet()) {
                answers.put(field, Console.ask(Console.YELLOW + "│ " + Console.RESET + field + ": "));
            }
        }
        String confirm = Console.ask(Console.YELLOW + "└─ Send to the clinic? [Y/n] " + Console.RESET);
        return confirm != null && confirm.trim().toLowerCase().startsWith("n")
                ? new ElicitResult(ElicitResult.Action.DECLINE, null)
                : new ElicitResult(ElicitResult.Action.ACCEPT, answers);
    }

    @McpProgress(clients = "clinic")
    public void onProgress(ProgressNotification progress) {
        System.out.printf("%s  ⏳ %s (%.0f/%.0f)%s%n", Console.DIM, progress.message(),
                progress.progress(), progress.total() == null ? 0 : progress.total(), Console.RESET);
    }

    @McpLogging(clients = "clinic")
    public void onLog(LoggingMessageNotification log) {
        System.out.println(Console.DIM + "  📝 server: " + log.data() + Console.RESET);
    }
}
