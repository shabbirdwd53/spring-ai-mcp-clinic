package com.dailycodebuffer.receptionist;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * A terminal chat for the clinic's front desk. It has NO clinic code of its own:
 * every tool comes from the MCP server.
 */
@Component
public class ReceptionistChat implements CommandLineRunner {

    private final ChatClient chatClient;
    private final List<McpSyncClient> mcpClients;

    public ReceptionistChat(ChatClient.Builder builder,
                            SyncMcpToolCallbackProvider mcpTools,   // all tools from all connected MCP servers
                            List<McpSyncClient> mcpClients,
                            ChatMemory chatMemory) {
        this.mcpClients = mcpClients;

        // Resources are app-controlled: WE decide to load the clinic policies into the system prompt.
        String policies = readResource("clinic://policies");

        this.chatClient = builder
                .defaultSystem("""
                        You are the friendly front-desk assistant of CityCare Clinics, Mumbai.
                        Use the clinic tools for every fact about doctors, slots and appointments. Never invent them.
                        Keep answers short. Times are in IST.

                        Clinic policies:
                        """ + policies)
                .defaultToolCallbacks(mcpTools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    @Override
    public void run(String... args) {
        McpSyncClient clinic = mcpClients.getFirst();
        System.out.println();
        System.out.println(Console.BOLD + "🏥 CityCare front desk" + Console.RESET + Console.DIM
                + "  (connected to MCP server: " + clinic.getServerInfo().name() + " " + clinic.getServerInfo().version()
                + ", " + clinic.listTools().tools().size() + " tools)" + Console.RESET);
        System.out.println(Console.DIM + "Type a message, /doctors to read a resource, or /quit" + Console.RESET);

        String conversationId = UUID.randomUUID().toString();
        while (true) {
            String line = Console.ask("\nyou › ");
            if (line == null || line.equalsIgnoreCase("/quit")) {
                break;
            }
            if (line.isBlank()) {
                continue;
            }
            if (line.equals("/doctors")) {
                System.out.println(readResource("clinic://doctors"));
                continue;
            }
            String answer = chatClient.prompt()
                    .user(line)
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                    // A progress token lets the server stream progress updates back to us
                    .toolContext(java.util.Map.of("progressToken", "desk-" + System.nanoTime()))
                    .call()
                    .content();
            System.out.println("\n" + Console.CYAN + "desk › " + Console.RESET + answer);
        }
        System.exit(0);
    }

    private String readResource(String uri) {
        var result = mcpClients.getFirst().readResource(new McpSchema.ReadResourceRequest(uri));
        return ((McpSchema.TextResourceContents) result.contents().getFirst()).text();
    }
}
