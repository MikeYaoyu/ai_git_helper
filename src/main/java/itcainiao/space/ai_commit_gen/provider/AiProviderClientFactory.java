package itcainiao.space.ai_commit_gen.provider;

public final class AiProviderClientFactory {

    public static final String OPENAI_RESPONSES = "responses";
    public static final String OPENAI_COMPATIBLE_CHAT_COMPLETIONS = "chat_completions";

    private AiProviderClientFactory() {
    }

    public static AiProviderClient create(String apiType, String apiKey, String baseUrl) {
        if (OPENAI_COMPATIBLE_CHAT_COMPLETIONS.equals(apiType)) {
            return new OpenAiCompatibleChatProviderClient(apiKey, baseUrl);
        }

        return new OpenAiResponsesProviderClient(apiKey, baseUrl);
    }
}
