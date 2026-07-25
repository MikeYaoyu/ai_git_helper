package itcainiao.space.ai_commit_gen;

public final class PromptDefaults {

    public static final String DEFAULT_SYSTEM_PROMPT = """
            Generate git commit message with gitmoji emoji based on code diff.
            Format: [Emoji] type(scope): short summary
            Mapping rule:
            ✨ feat: new feature
            🐛 fix: bug fix
            📝 docs: documentation
            🎨 style: code format
            ♻️ refactor: refactor
            ⚡️ perf: performance improve
            ✅ test: test case
            🔧 chore: build/config/deps
            🧹 clean: remove unused code

            Summary less than 50 characters, no trailing period.
            Only output commit message, no extra text.

            Code Diff:
            {{diff_content}}
            """;

    private PromptDefaults() {

    }
}
