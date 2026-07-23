package itcainiao.space.ai_commit_gen.settings;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import org.jetbrains.annotations.NotNull;

@State(
        name = "AiCommitGenSettings",
        storages = @Storage("aiCommitGen.xml")
)
public class AiCommitGenSettingsState implements PersistentStateComponent<AiCommitGenSettingsState.State> {

    public static class State {
        public String model = "gpt-5.2";
        public int maxDiffChars = 20000;
        public boolean includeUnversionedFiles = true;
    }

    private State state = new State();

    public static AiCommitGenSettingsState getInstance() {
        return ApplicationManager.getApplication().getService(AiCommitGenSettingsState.class);
    }

    @Override
    public State getState() {
        return state;
    }

    @Override
    public void loadState(@NotNull State state) {
        this.state = state;
    }
}
