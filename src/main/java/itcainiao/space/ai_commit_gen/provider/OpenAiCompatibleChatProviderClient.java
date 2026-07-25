package itcainiao.space.ai_commit_gen.provider;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import itcainiao.space.ai_commit_gen.PromptDefaults;

import java.io.IOException;

public class OpenAiCompatibleChatProviderClient extends AbstractOpenAiProviderClient {

    public OpenAiCompatibleChatProviderClient(String apiKey, String baseUrl) {
        super(apiKey, baseUrl);
    }

    @Override
    public String generateCommitMessage(GenerateCommitMessageRequest request) throws IOException, InterruptedException {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", request.model());

        JsonArray messages = new JsonArray();
        messages.add(createMessage("system", normalizeSystemPrompt(request.systemPrompt())));
        messages.add(createMessage("user", createUserPrompt(request)));
        requestBody.add("messages", messages);

        String responseBody = postJson("/chat/completions", requestBody.toString());
        return parseMessageContent(responseBody).trim();
    }

    private JsonObject createMessage(String role, String content) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", content);
        return message;
    }

    private String parseMessageContent(String responseBody) throws IOException {
        JsonObject response = parseJsonObject(responseBody);
        if (!response.has("choices") || !response.get("choices").isJsonArray() || response.getAsJsonArray("choices").isEmpty()) {
            throw new IOException("Chat Completions response did not contain choices.");
        }

        JsonObject firstChoice = response.getAsJsonArray("choices").get(0).getAsJsonObject();
        if (!firstChoice.has("message") || !firstChoice.get("message").isJsonObject()) {
            throw new IOException("Chat Completions response did not contain a message.");
        }

        JsonObject message = firstChoice.getAsJsonObject("message");
        if (!message.has("content") || message.get("content").isJsonNull()) {
            throw new IOException("Chat Completions response did not contain generated text.");
        }

        return message.get("content").getAsString();
    }

    private String normalizeSystemPrompt(String systemPrompt) {
        return systemPrompt == null || systemPrompt.isBlank()
                ? PromptDefaults.DEFAULT_SYSTEM_PROMPT
                : systemPrompt;
    }
}
