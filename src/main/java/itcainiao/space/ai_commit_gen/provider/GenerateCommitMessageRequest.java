package itcainiao.space.ai_commit_gen.provider;

public record GenerateCommitMessageRequest(
        String model,
        String systemPrompt,
        String commitLanguage,
        String diffSummary
) {
}
