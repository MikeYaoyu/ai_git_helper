package itcainiao.space.ai_commit_gen.provider;

import com.google.gson.JsonObject;
import itcainiao.space.ai_commit_gen.PromptDefaults;

import java.io.IOException;

public class OpenAiResponsesProviderClient extends AbstractOpenAiProviderClient {

    public OpenAiResponsesProviderClient(String apiKey, String baseUrl) {
        super(apiKey, baseUrl);
    }

    @Override
    public String generateCommitMessage(GenerateCommitMessageRequest request) throws IOException, InterruptedException {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", request.model());
        requestBody.addProperty("instructions", normalizeSystemPrompt(request.systemPrompt()));
        requestBody.addProperty("input", createUserPrompt(request));

        String responseBody = postJson("/responses", requestBody.toString());
        return parseOutputText(responseBody).trim();
    }

    private String parseOutputText(String responseBody) throws IOException {
        JsonObject response = parseJsonObject(responseBody);
        if (response.has("output_text") && !response.get("output_text").isJsonNull()) {
            return response.get("output_text").getAsString();
        }

        if (!response.has("output") || !response.get("output").isJsonArray()) {
            throw new IOException("OpenAI Responses API response did not contain generated text.");
        }

        StringBuilder text = new StringBuilder();
        for (var outputItem : response.getAsJsonArray("output")) {
            JsonObject outputObject = outputItem.getAsJsonObject();
            if (!outputObject.has("content") || !outputObject.get("content").isJsonArray()) {
                continue;
            }

            for (var contentItem : outputObject.getAsJsonArray("content")) {
                JsonObject contentObject = contentItem.getAsJsonObject();
                if (contentObject.has("text") && !contentObject.get("text").isJsonNull()) {
                    text.append(contentObject.get("text").getAsString());
                }
            }
        }

        if (text.isEmpty()) {
            throw new IOException("OpenAI Responses API response did not contain generated text.");
        }

        return text.toString();
    }

    private String normalizeSystemPrompt(String systemPrompt) {
        return systemPrompt == null || systemPrompt.isBlank()
                ? PromptDefaults.DEFAULT_SYSTEM_PROMPT
                : systemPrompt;
    }
}
