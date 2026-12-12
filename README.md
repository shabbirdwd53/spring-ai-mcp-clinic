# CityCare Clinic: MCP with Spring AI

Two Spring Boot apps (Java 21, Spring Boot 4.1.3, Spring AI 2.1.0, MCP Java SDK 2.2.0):

| Project | Role | Port |
|---|---|---|
| `clinic-mcp-server/` | The clinic's backend (JPA + H2 + REST) **plus** an MCP server: 7 tools, 2 resources + 1 template, 2 prompts, 2 completions | 8080 (`/mcp`, `/api`) |
| `clinic-receptionist/` | A terminal chat app: a Spring AI **MCP client** that uses the server's tools, answers elicitation forms and shows progress | — |

## Run the server
```bash
cd clinic-mcp-server && mvn spring-boot:run
```
Data is seeded on every start (in-memory H2). Tomorrow evening Dr. Mehta (Andheri dentist) has only **18:30** and **19:30** free.
Check the normal REST API: `curl localhost:8080/api/appointments`

## Connect a host
**MCP Inspector**
```bash
npx @modelcontextprotocol/inspector              # UI: Transport "Streamable HTTP", URL http://localhost:8080/mcp
npx @modelcontextprotocol/inspector --cli http://localhost:8080/mcp --transport http --method tools/list
```
**Claude Code** (HTTP)
```bash
claude mcp add --transport http clinic http://localhost:8080/mcp
```
**Claude Desktop** (STDIO, the jar is started by Claude): Settings → **Desktop app → Developer** → Edit Config, or edit `~/Library/Application Support/Claude/claude_desktop_config.json` directly (add an `mcpServers` key next to `preferences`), then fully quit (⌘Q) and reopen Claude. Use full paths: Claude Desktop does not see your shell PATH (find java with `/usr/libexec/java_home`)
```json
{
  "mcpServers": {
    "citycare-clinic": {
      "command": "/ABSOLUTE/PATH/TO/java",
      "args": ["-jar", "/ABSOLUTE/PATH/clinic-mcp-server/target/clinic-mcp-server-1.0.0.jar",
               "--spring.profiles.active=stdio"]
    }
  }
}
```
Build the jar first: `mvn -DskipTests package`. In STDIO mode stdout is the protocol, so console logging is off (log file: `$TMPDIR/clinic-mcp-stdio.log`). STDIO runs its own in-memory DB.

## Run the client
```bash
cd clinic-receptionist && mvn -DskipTests package
java -jar target/clinic-receptionist-1.0.0.jar                         # Claude (ANTHROPIC_API_KEY)
AI_PROVIDER=ollama java -jar target/clinic-receptionist-1.0.0.jar      # local qwen3.5:9b
```
Try: `I need a dentist in Andheri tomorrow evening, I have tooth pain. Book the 6:30 PM slot.`
The server pops a form in the terminal (fullName, phone). Then `/doctors` reads a resource.

## The 2026-07-28 ("MODERN") protocol
```bash
java -jar clinic-mcp-server/target/clinic-mcp-server-1.0.0.jar --server.port=8081 --spring.ai.mcp.server.protocol=MODERN
curl -s -X POST localhost:8081/mcp -H 'content-type: application/json' -H 'accept: application/json, text/event-stream' \
  -H 'MCP-Protocol-Version: 2026-07-28' -H 'Mcp-Method: tools/list' \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{"_meta":{"io.modelcontextprotocol/protocolVersion":"2026-07-28","io.modelcontextprotocol/clientCapabilities":{}}}}'
```
One request, no handshake, no session. `book_appointment` and `find_earliest_slot` are **skipped** with a warning,
because they take `McpSyncRequestContext` (a session). On MODERN you'd use `McpModernRequestContext` + `InputRequiredResult`.

## Verified (2026-12-04)
- Inspector: tools/list, resources, template read, prompts/get, booking validation (`18:00 is not free…`)
- Completion: prompt arg `branch` "P" → `Powai`; resource `{doctorId}` "dr-k" → `dr-kulkarni`
- Claude Code (headless): find_doctors → available_slots → book_appointment → elicitation sent (headless auto-cancels → "Booking NOT made")
- Receptionist client (Claude Sonnet 5.5): elicitation form → booked **APT-1042**, visible in `/api/appointments`; progress + log notifications streamed
- STDIO via Inspector; MODERN via raw curl (5 tools, 2 skipped)
