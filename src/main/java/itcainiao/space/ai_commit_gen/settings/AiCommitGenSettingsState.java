package itcainiao.space.ai_commit_gen.settings;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import itcainiao.space.ai_commit_gen.PromptDefaults;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@State(
        name = "AiCommitGenSettings",
        storages = @Storage("aiCommitGen.xml")
)
public class AiCommitGenSettingsState implements PersistentStateComponent<AiCommitGenSettingsState.State> {

    public static class State {
        public String model = "";
        public String baseUrl = "https://api.openai.com/v1";
        public String apiType = "responses";
        public String commitLanguage = "English";
        public int maxDiffChars = 20000;
        public boolean includeUnversionedFiles = true;
        public String activePromptName = "Default";
        public List<PromptTemplate> prompts = createDefaultPrompts();

        public String getActivePromptContent() {
            ensurePrompts();
            return prompts.stream()
                    .filter(prompt -> Objects.equals(prompt.name, activePromptName))
                    .findFirst()
                    .map(prompt -> prompt.content)
                    .orElse(prompts.get(0).content);
        }

        public void ensurePrompts() {
            if (prompts == null || prompts.isEmpty()) {
                prompts = createDefaultPrompts();
            }

            if (activePromptName == null || activePromptName.isBlank()) {
                activePromptName = prompts.get(0).name;
            }
        }
    }

    public static class PromptTemplate {
        public String name;
        public String content;

        public PromptTemplate() {
        }

        public PromptTemplate(String name, String content) {
            this.name = name;
            this.content = content;
        }
    }

    private State state = new State();

    public static AiCommitGenSettingsState getInstance() {
        return ApplicationManager.getApplication().getService(AiCommitGenSettingsState.class);
    }

    @Override
    public State getState() {
        state.ensurePrompts();
        return state;
    }

    @Override
    public void loadState(@NotNull State state) {
        this.state = state;
        this.state.ensurePrompts();
    }

    private static List<PromptTemplate> createDefaultPrompts() {
        List<PromptTemplate> prompts = new ArrayList<>();
        prompts.add(new PromptTemplate(
                "Default",
                PromptDefaults.DEFAULT_SYSTEM_PROMPT
        ));
        return prompts;
    }
}
