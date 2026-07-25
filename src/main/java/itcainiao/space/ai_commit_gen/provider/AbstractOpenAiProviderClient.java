package itcainiao.space.ai_commit_gen.provider;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

abstract class AbstractOpenAiProviderClient implements AiProviderClient {

    protected final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    protected final String apiKey;
    protected final String baseUrl;

    protected AbstractOpenAiProviderClient(String apiKey, String baseUrl) {
        this.apiKey = apiKey;
        this.baseUrl = trimTrailingSlash(baseUrl);
    }

    @Override
    public List<String> listModels() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/models"))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + apiKey)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        ensureSuccess(response, "Fetch models failed");

        return parseModels(response.body());
    }

    protected String postJson(String endpointPath, String requestBody) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + endpointPath))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        ensureSuccess(response, "AI provider request failed");

        return response.body();
    }

    protected String createUserPrompt(GenerateCommitMessageRequest request) {
        String commitLanguage = request.commitLanguage() == null || request.commitLanguage().isBlank()
                ? "English"
                : request.commitLanguage().trim();
        return "Generate a Git commit message in " + commitLanguage + " for these changes:\n\n" + request.diffSummary();
    }

    protected JsonObject parseJsonObject(String responseBody) {
        return JsonParser.parseString(responseBody).getAsJsonObject();
    }

    private void ensureSuccess(HttpResponse<String> response, String message) throws IOException {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException(message + ": HTTP " + response.statusCode() + " " + response.body());
        }
    }

    private List<String> parseModels(String responseBody) {
        JsonObject response = parseJsonObject(responseBody);
        if (!response.has("data") || !response.get("data").isJsonArray()) {
            return List.of();
        }

        List<String> models = new ArrayList<>();
        for (var modelItem : response.getAsJsonArray("data")) {
            JsonObject modelObject = modelItem.getAsJsonObject();
            if (modelObject.has("id") && !modelObject.get("id").isJsonNull()) {
                models.add(modelObject.get("id").getAsString());
            }
        }

        Collections.sort(models);
        return models;
    }

    private String trimTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "https://api.openai.com/v1";
        }

        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
