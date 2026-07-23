package itcainiao.space.ai_commit_gen.settings;

import com.intellij.openapi.options.Configurable;
import com.intellij.ui.JBIntSpinner;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBPasswordField;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.Nullable;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.util.Arrays;

public class AiCommitGenConfigurable implements Configurable {

    private JPanel panel;
    private JBPasswordField apiKeyField;
    private JBTextField modelField;
    private JBIntSpinner maxDiffCharsSpinner;
    private JBCheckBox includeUnversionedFilesCheckBox;

    @Override
    public @Nls String getDisplayName() {
        return "AI Commit Gen";
    }

    @Override
    public @Nullable JComponent createComponent() {
        apiKeyField = new JBPasswordField();
        apiKeyField.getEmptyText().setText("Use OPENAI_API_KEY environment variable if empty");

        modelField = new JBTextField();
        modelField.getEmptyText().setText("gpt-5.2");

        maxDiffCharsSpinner = new JBIntSpinner(20000, 1000, 200000, 1000);
        includeUnversionedFilesCheckBox = new JBCheckBox("Include unversioned files when generating commit messages");

        panel = FormBuilder.createFormBuilder()
                .addLabeledComponent("OpenAI API Key:", apiKeyField)
                .addTooltip("Stored with IntelliJ PasswordSafe. Leave empty to read OPENAI_API_KEY from the environment.")
                .addLabeledComponent("Model:", modelField)
                .addLabeledComponent("Max diff characters:", maxDiffCharsSpinner)
                .addComponent(includeUnversionedFilesCheckBox)
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();

        reset();
        return panel;
    }

    @Override
    public boolean isModified() {
        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();

        return !Arrays.equals(apiKeyField.getPassword(), toChars(AiCommitGenSecretStore.getApiKey()))
                || !modelField.getText().trim().equals(state.model)
                || maxDiffCharsSpinner.getNumber() != state.maxDiffChars
                || includeUnversionedFilesCheckBox.isSelected() != state.includeUnversionedFiles;
    }

    @Override
    public void apply() {
        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();
        state.model = normalizeModel(modelField.getText());
        state.maxDiffChars = maxDiffCharsSpinner.getNumber();
        state.includeUnversionedFiles = includeUnversionedFilesCheckBox.isSelected();

        AiCommitGenSecretStore.setApiKey(new String(apiKeyField.getPassword()));
    }

    @Override
    public void reset() {
        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();
        apiKeyField.setText(nullToEmpty(AiCommitGenSecretStore.getApiKey()));
        modelField.setText(state.model);
        maxDiffCharsSpinner.setNumber(state.maxDiffChars);
        includeUnversionedFilesCheckBox.setSelected(state.includeUnversionedFiles);
    }

    @Override
    public void disposeUIResources() {
        panel = null;
        apiKeyField = null;
        modelField = null;
        maxDiffCharsSpinner = null;
        includeUnversionedFilesCheckBox = null;
    }

    private String normalizeModel(String model) {
        String normalizedModel = model == null ? "" : model.trim();
        return normalizedModel.isEmpty() ? "gpt-5.2" : normalizedModel;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private char[] toChars(String value) {
        return nullToEmpty(value).toCharArray();
    }
}
