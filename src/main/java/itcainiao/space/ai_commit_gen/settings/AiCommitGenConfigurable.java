package itcainiao.space.ai_commit_gen.settings;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.fileTypes.PlainTextFileType;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.Messages;
import com.intellij.ui.EditorTextField;
import com.intellij.ui.JBIntSpinner;
import com.intellij.ui.OnePixelSplitter;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBPasswordField;
import com.intellij.ui.components.JBTabbedPane;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.UIUtil;
import itcainiao.space.ai_commit_gen.PromptDefaults;
import itcainiao.space.ai_commit_gen.provider.AiProviderClient;
import itcainiao.space.ai_commit_gen.provider.AiProviderClientFactory;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class AiCommitGenConfigurable implements Configurable {

    private static final String PROVIDER_OPENAI_OFFICIAL = "OpenAI Official";
    private static final String PROVIDER_OPENAI_COMPATIBLE = "OpenAI Compatible";

    private JPanel panel;
    private JBPasswordField apiKeyField;
    private JComboBox<String> modelComboBox;
    private JButton fetchModelsButton;
    private JBTextField baseUrlField;
    private JComboBox<String> providerComboBox;
    private JComboBox<String> commitLanguageComboBox;
    private JComboBox<String> activePromptComboBox;
    private JBIntSpinner maxDiffCharsSpinner;
    private JBCheckBox includeUnversionedFilesCheckBox;
    private DefaultListModel<AiCommitGenSettingsState.PromptTemplate> promptListModel;
    private JList<AiCommitGenSettingsState.PromptTemplate> promptList;
    private JBTextField promptNameField;
    private EditorTextField promptContentArea;
    private JButton addPromptButton;
    private JButton removePromptButton;
    private int currentPromptIndex = -1;
    private boolean updatingPromptFields;

    @Override
    public @Nls String getDisplayName() {
        return "AI Git Helper";
    }

    @Override
    public @Nullable JComponent createComponent() {
        apiKeyField = new JBPasswordField();
        apiKeyField.getEmptyText().setText("Use OPENAI_API_KEY environment variable if empty");

        modelComboBox = new ComboBox<>();
        modelComboBox.setEditable(true);

        fetchModelsButton = new JButton("Fetch Models");
        fetchModelsButton.addActionListener(event -> fetchModels());

        baseUrlField = new JBTextField();
        baseUrlField.getEmptyText().setText("https://api.openai.com/v1");

        providerComboBox = new ComboBox<>(new String[]{PROVIDER_OPENAI_OFFICIAL, PROVIDER_OPENAI_COMPATIBLE});
        commitLanguageComboBox = new ComboBox<>(new String[]{"简体中文", "English", "繁體中文", "日本語", "한국어"});
        commitLanguageComboBox.setEditable(true);
        activePromptComboBox = new ComboBox<>();

        maxDiffCharsSpinner = new JBIntSpinner(20000, 1000, 200000, 1000);
        includeUnversionedFilesCheckBox = new JBCheckBox("Include unversioned files when generating commit messages");

        createPromptComponents();

        JBTabbedPane tabbedPane = new JBTabbedPane();
        tabbedPane.addTab("General", createScrollablePanel(createGeneralPanel()));
        tabbedPane.addTab("Prompts", createPromptsPanel());

        panel = new JPanel(new BorderLayout());
        panel.add(tabbedPane, BorderLayout.CENTER);

        reset();
        return panel;
    }

    private JPanel createGeneralPanel() {
        return FormBuilder.createFormBuilder()
                .addLabeledComponent("Provider:", providerComboBox)
                .addTooltip("OpenAI Official uses the Responses API. OpenAI Compatible uses Chat Completions.")
                .addLabeledComponent("Base URL:", baseUrlField)
                .addTooltip("Use https://api.openai.com/v1 for OpenAI Official, or a compatible provider's /v1 base URL.")
                .addLabeledComponent("OpenAI API Key:", apiKeyField)
                .addTooltip("Stored with IntelliJ PasswordSafe. Leave empty to read OPENAI_API_KEY from the environment.")
                .addLabeledComponent("Model:", createModelComponent())
                .addLabeledComponent("Commit language:", commitLanguageComboBox)
                .addLabeledComponent("Active prompt:", activePromptComboBox)
                .addLabeledComponent("Max diff characters:", maxDiffCharsSpinner)
                .addComponent(includeUnversionedFilesCheckBox)
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();
    }

    private JScrollPane createScrollablePanel(JComponent component) {
        JScrollPane scrollPane = new JScrollPane(component);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(16);
        return scrollPane;
    }

    @Override
    public boolean isModified() {
        syncCurrentPromptFields();
        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();

        return !Arrays.equals(apiKeyField.getPassword(), toChars(AiCommitGenSecretStore.getApiKey()))
                || !getSelectedModel().equals(state.model)
                || !normalizeBaseUrl(baseUrlField.getText()).equals(state.baseUrl)
                || !getSelectedProviderApiType().equals(state.apiType)
                || !normalizeCommitLanguage(getSelectedCommitLanguage()).equals(state.commitLanguage)
                || !Objects.equals(getSelectedActivePromptName(), state.activePromptName)
                || !samePrompts(getPromptTemplates(), state.prompts)
                || maxDiffCharsSpinner.getNumber() != state.maxDiffChars
                || includeUnversionedFilesCheckBox.isSelected() != state.includeUnversionedFiles;
    }

    @Override
    public void apply() {
        syncCurrentPromptFields();

        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();
        state.model = normalizeModel(getSelectedModel());
        state.baseUrl = normalizeBaseUrl(baseUrlField.getText());
        state.apiType = getSelectedProviderApiType();
        state.commitLanguage = normalizeCommitLanguage(getSelectedCommitLanguage());
        state.prompts = getPromptTemplates();
        state.activePromptName = getSelectedActivePromptName();
        state.maxDiffChars = maxDiffCharsSpinner.getNumber();
        state.includeUnversionedFiles = includeUnversionedFilesCheckBox.isSelected();

        AiCommitGenSecretStore.setApiKey(new String(apiKeyField.getPassword()));
    }

    @Override
    public void reset() {
        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();
        apiKeyField.setText(nullToEmpty(AiCommitGenSecretStore.getApiKey()));
        setSelectedModel(state.model);
        baseUrlField.setText(state.baseUrl);
        providerComboBox.setSelectedItem(getProviderFromApiType(state.apiType));
        setSelectedCommitLanguage(state.commitLanguage);
        setPromptTemplates(state.prompts, state.activePromptName);
        maxDiffCharsSpinner.setNumber(state.maxDiffChars);
        includeUnversionedFilesCheckBox.setSelected(state.includeUnversionedFiles);
    }

    @Override
    public void disposeUIResources() {
        panel = null;
        apiKeyField = null;
        modelComboBox = null;
        fetchModelsButton = null;
        baseUrlField = null;
        providerComboBox = null;
        commitLanguageComboBox = null;
        activePromptComboBox = null;
        maxDiffCharsSpinner = null;
        includeUnversionedFilesCheckBox = null;
        promptListModel = null;
        promptList = null;
        promptNameField = null;
        promptContentArea = null;
        addPromptButton = null;
        removePromptButton = null;
        currentPromptIndex = -1;
    }

    private JPanel createModelComponent() {
        JPanel modelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        Dimension fetchModelsButtonSize = new Dimension(120, fetchModelsButton.getPreferredSize().height);
        Dimension modelComboBoxSize = new Dimension(420, modelComboBox.getPreferredSize().height);

        modelPanel.setOpaque(false);
        modelComboBox.setPreferredSize(modelComboBoxSize);
        modelComboBox.setMinimumSize(modelComboBoxSize);
        fetchModelsButton.setPreferredSize(fetchModelsButtonSize);
        fetchModelsButton.setMinimumSize(fetchModelsButtonSize);
        modelPanel.add(modelComboBox);
        modelPanel.add(Box.createHorizontalStrut(8));
        modelPanel.add(fetchModelsButton);
        return modelPanel;
    }

    private void fetchModels() {
        String apiKey = getEffectiveApiKeyFromForm();
        if (apiKey == null || apiKey.isBlank()) {
            Messages.showErrorDialog(panel, "OpenAI API key is not configured.", "AI Git Helper");
            return;
        }

        String apiType = getSelectedProviderApiType();
        String baseUrl = normalizeBaseUrl(baseUrlField.getText());

        setFetchModelsButtonEnabled(false);

        ProgressManager.getInstance().run(new Task.Backgroundable(null, "Fetching OpenAI models", true) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                try {
                    indicator.setIndeterminate(true);

                    AiProviderClient client = AiProviderClientFactory.create(
                            apiType,
                            apiKey,
                            baseUrl
                    );
                    List<String> models = client.listModels();

                    ApplicationManager.getApplication().invokeLater(() -> updateModelOptions(models));
                } catch (Exception exception) {
                    ApplicationManager.getApplication().invokeLater(() ->
                            Messages.showErrorDialog(panel, exception.getMessage(), "AI Git Helper")
                    );
                } finally {
                    ApplicationManager.getApplication().invokeLater(() -> setFetchModelsButtonEnabled(true));
                }
            }
        });
    }

    private void updateModelOptions(List<String> models) {
        if (modelComboBox == null) {
            return;
        }

        if (models == null || models.isEmpty()) {
            Messages.showInfoMessage(panel, "No models were returned by the configured endpoint.", "AI Git Helper");
            return;
        }

        String currentModel = normalizeModel(getSelectedModel());
        modelComboBox.removeAllItems();
        for (String model : models) {
            modelComboBox.addItem(model);
        }
        setSelectedModel(models.contains(currentModel) ? currentModel : models.get(0));
    }

    private void setFetchModelsButtonEnabled(boolean enabled) {
        if (fetchModelsButton != null) {
            fetchModelsButton.setEnabled(enabled);
        }
    }

    private void createPromptComponents() {
        promptListModel = new DefaultListModel<>();
        promptList = new JBList<>(promptListModel);
        promptList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        promptList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list,
                    Object value,
                    int index,
                    boolean isSelected,
                    boolean cellHasFocus
            ) {
                AiCommitGenSettingsState.PromptTemplate prompt = (AiCommitGenSettingsState.PromptTemplate) value;
                return super.getListCellRendererComponent(
                        list,
                        prompt == null ? "" : prompt.name,
                        index,
                        isSelected,
                        cellHasFocus
                );
            }
        });
        promptList.addListSelectionListener(event -> {
            if (event.getValueIsAdjusting() || updatingPromptFields) {
                return;
            }

            syncPromptFields(currentPromptIndex);
            currentPromptIndex = promptList.getSelectedIndex();
            loadPromptFields(currentPromptIndex);
        });

        promptNameField = new JBTextField();
        promptNameField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                updateCurrentPromptName();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                updateCurrentPromptName();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                updateCurrentPromptName();
            }
        });

        promptContentArea = new EditorTextField("", null, PlainTextFileType.INSTANCE) {
            @Override
            protected EditorEx createEditor() {
                EditorEx editor = super.createEditor();
                editor.setColorsScheme(EditorColorsManager.getInstance().getGlobalScheme());
                return editor;
            }
        };
        promptContentArea.setBackground(UIUtil.getTextFieldBackground());
        promptContentArea.setForeground(UIUtil.getTextFieldForeground());
        promptContentArea.setOneLineMode(false);
        promptContentArea.setPreferredSize(new Dimension(600, 420));

        addPromptButton = new JButton("Add");
        addPromptButton.addActionListener(event -> addPrompt());

        removePromptButton = new JButton("Remove");
        removePromptButton.addActionListener(event -> removeSelectedPrompt());
    }

    private JPanel createPromptsPanel() {
        JPanel leftPanel = new JPanel(new BorderLayout(0, 8));
        leftPanel.add(new JScrollPane(promptList), BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new GridLayout(1, 2, 8, 0));
        buttonPanel.add(addPromptButton);
        buttonPanel.add(removePromptButton);
        leftPanel.add(buttonPanel, BorderLayout.SOUTH);

        JPanel editorPanel = createPromptEditorPanel();

        OnePixelSplitter splitter = new OnePixelSplitter(false, 0.25f);
        splitter.setFirstComponent(leftPanel);
        splitter.setSecondComponent(editorPanel);

        JPanel promptsPanel = new JPanel(new BorderLayout());
        promptsPanel.add(splitter, BorderLayout.CENTER);
        return promptsPanel;
    }

    private JPanel createPromptEditorPanel() {
        JPanel editorPanel = new JPanel(new GridBagLayout());

        GridBagConstraints nameLabelConstraints = new GridBagConstraints();
        nameLabelConstraints.gridx = 0;
        nameLabelConstraints.gridy = 0;
        nameLabelConstraints.anchor = GridBagConstraints.WEST;
        nameLabelConstraints.insets = new Insets(0, 0, 8, 8);
        editorPanel.add(new JLabel("Name:"), nameLabelConstraints);

        GridBagConstraints nameFieldConstraints = new GridBagConstraints();
        nameFieldConstraints.gridx = 1;
        nameFieldConstraints.gridy = 0;
        nameFieldConstraints.weightx = 1;
        nameFieldConstraints.fill = GridBagConstraints.HORIZONTAL;
        nameFieldConstraints.insets = new Insets(0, 0, 8, 0);
        editorPanel.add(promptNameField, nameFieldConstraints);

        GridBagConstraints promptLabelConstraints = new GridBagConstraints();
        promptLabelConstraints.gridx = 0;
        promptLabelConstraints.gridy = 1;
        promptLabelConstraints.anchor = GridBagConstraints.NORTHWEST;
        promptLabelConstraints.insets = new Insets(0, 0, 0, 8);
        editorPanel.add(new JLabel("Prompt:"), promptLabelConstraints);

        GridBagConstraints promptFieldConstraints = new GridBagConstraints();
        promptFieldConstraints.gridx = 1;
        promptFieldConstraints.gridy = 1;
        promptFieldConstraints.weightx = 1;
        promptFieldConstraints.weighty = 1;
        promptFieldConstraints.fill = GridBagConstraints.BOTH;
        editorPanel.add(promptContentArea, promptFieldConstraints);

        return editorPanel;
    }

    private void addPrompt() {
        syncCurrentPromptFields();
        AiCommitGenSettingsState.PromptTemplate prompt = new AiCommitGenSettingsState.PromptTemplate(
                createUniquePromptName("New Prompt"),
                null
        );
        promptListModel.addElement(prompt);
        refreshActivePromptOptions(prompt.name);
        promptList.setSelectedIndex(promptListModel.size() - 1);
    }

    private void removeSelectedPrompt() {
        int selectedIndex = promptList.getSelectedIndex();
        if (selectedIndex < 0 || promptListModel.size() <= 1) {
            Messages.showInfoMessage(panel, "At least one prompt is required.", "AI Git Helper");
            return;
        }

        String removedPromptName = promptListModel.get(selectedIndex).name;
        promptListModel.remove(selectedIndex);
        currentPromptIndex = -1;

        int nextIndex = Math.min(selectedIndex, promptListModel.size() - 1);
        promptList.setSelectedIndex(nextIndex);

        String activePromptName = Objects.equals(getSelectedActivePromptName(), removedPromptName)
                ? promptListModel.get(nextIndex).name
                : getSelectedActivePromptName();
        refreshActivePromptOptions(activePromptName);
    }

    private void syncCurrentPromptFields() {
        syncPromptFields(currentPromptIndex);
    }

    private void syncPromptFields(int index) {
        if (index < 0 || index >= promptListModel.size()) {
            return;
        }

        AiCommitGenSettingsState.PromptTemplate prompt = promptListModel.get(index);
        prompt.name = normalizePromptName(promptNameField.getText(), index);
        prompt.content = normalizePromptContent(promptContentArea.getText());
        promptList.repaint();
        refreshActivePromptOptions(getSelectedActivePromptName());
    }

    private void loadPromptFields(int index) {
        updatingPromptFields = true;
        try {
            if (index < 0 || index >= promptListModel.size()) {
                promptNameField.setText("");
                promptContentArea.setText("");
                return;
            }

            AiCommitGenSettingsState.PromptTemplate prompt = promptListModel.get(index);
            promptNameField.setText(nullToEmpty(prompt.name));
            promptContentArea.setText(nullToEmpty(prompt.content));
        } finally {
            updatingPromptFields = false;
        }
    }

    private void updateCurrentPromptName() {
        if (updatingPromptFields || currentPromptIndex < 0 || currentPromptIndex >= promptListModel.size()) {
            return;
        }

        promptListModel.get(currentPromptIndex).name = normalizePromptName(promptNameField.getText(), currentPromptIndex);
        promptList.repaint();
        refreshActivePromptOptions(getSelectedActivePromptName());
    }

    private void setPromptTemplates(List<AiCommitGenSettingsState.PromptTemplate> prompts, String activePromptName) {
        updatingPromptFields = true;
        try {
            promptListModel.clear();
            List<AiCommitGenSettingsState.PromptTemplate> safePrompts = prompts == null || prompts.isEmpty()
                    ? List.of(new AiCommitGenSettingsState.PromptTemplate("Default", PromptDefaults.DEFAULT_SYSTEM_PROMPT))
                    : prompts;

            for (AiCommitGenSettingsState.PromptTemplate prompt : safePrompts) {
                promptListModel.addElement(new AiCommitGenSettingsState.PromptTemplate(
                        normalizePromptName(prompt.name, promptListModel.size()),
                        normalizePromptContent(prompt.content)
                ));
            }

            currentPromptIndex = -1;
        } finally {
            updatingPromptFields = false;
        }

        refreshActivePromptOptions(activePromptName);
        promptList.setSelectedIndex(0);
    }

    private List<AiCommitGenSettingsState.PromptTemplate> getPromptTemplates() {
        List<AiCommitGenSettingsState.PromptTemplate> prompts = new ArrayList<>();
        for (int i = 0; i < promptListModel.size(); i++) {
            AiCommitGenSettingsState.PromptTemplate prompt = promptListModel.get(i);
            prompts.add(new AiCommitGenSettingsState.PromptTemplate(
                    normalizePromptName(prompt.name, i),
                    normalizePromptContent(prompt.content)
            ));
        }

        return prompts;
    }

    private void refreshActivePromptOptions(String preferredPromptName) {
        if (activePromptComboBox == null || promptListModel == null) {
            return;
        }

        String selectedPromptName = preferredPromptName == null || preferredPromptName.isBlank()
                ? getSelectedActivePromptName()
                : preferredPromptName;
        activePromptComboBox.removeAllItems();
        for (int i = 0; i < promptListModel.size(); i++) {
            activePromptComboBox.addItem(promptListModel.get(i).name);
        }

        if (containsActivePrompt(selectedPromptName)) {
            activePromptComboBox.setSelectedItem(selectedPromptName);
        } else if (activePromptComboBox.getItemCount() > 0) {
            activePromptComboBox.setSelectedIndex(0);
        }
    }

    private boolean containsActivePrompt(String promptName) {
        for (int i = 0; i < activePromptComboBox.getItemCount(); i++) {
            if (Objects.equals(promptName, activePromptComboBox.getItemAt(i))) {
                return true;
            }
        }

        return false;
    }

    private String getSelectedActivePromptName() {
        Object selectedPrompt = activePromptComboBox == null ? null : activePromptComboBox.getSelectedItem();
        return selectedPrompt == null ? "Default" : selectedPrompt.toString();
    }

    private boolean samePrompts(
            List<AiCommitGenSettingsState.PromptTemplate> left,
            List<AiCommitGenSettingsState.PromptTemplate> right
    ) {
        if (left == null || right == null || left.size() != right.size()) {
            return false;
        }

        for (int i = 0; i < left.size(); i++) {
            AiCommitGenSettingsState.PromptTemplate leftPrompt = left.get(i);
            AiCommitGenSettingsState.PromptTemplate rightPrompt = right.get(i);
            if (!Objects.equals(leftPrompt.name, rightPrompt.name)
                    || !Objects.equals(leftPrompt.content, rightPrompt.content)) {
                return false;
            }
        }

        return true;
    }

    private String createUniquePromptName(String baseName) {
        String promptName = baseName;
        int index = 2;
        while (containsPromptName(promptName, -1)) {
            promptName = baseName + " " + index;
            index++;
        }

        return promptName;
    }

    private boolean containsPromptName(String promptName, int ignoredIndex) {
        for (int i = 0; i < promptListModel.size(); i++) {
            if (i != ignoredIndex && Objects.equals(promptName, promptListModel.get(i).name)) {
                return true;
            }
        }

        return false;
    }

    private String normalizePromptName(String promptName, int index) {
        String normalizedPromptName = promptName == null ? "" : promptName.trim();
        if (normalizedPromptName.isEmpty()) {
            normalizedPromptName = "Prompt " + (index + 1);
        }

        if (!containsPromptName(normalizedPromptName, index)) {
            return normalizedPromptName;
        }

        int suffix = 2;
        String uniquePromptName = normalizedPromptName + " " + suffix;
        while (containsPromptName(uniquePromptName, index)) {
            suffix++;
            uniquePromptName = normalizedPromptName + " " + suffix;
        }

        return uniquePromptName;
    }

    private String normalizePromptContent(String promptContent) {
        String normalizedPromptContent = promptContent == null ? "" : promptContent.trim();
        return normalizedPromptContent.isEmpty()
                ? PromptDefaults.DEFAULT_SYSTEM_PROMPT
                : normalizedPromptContent;
    }

    private String getEffectiveApiKeyFromForm() {
        String configuredApiKey = new String(apiKeyField.getPassword()).trim();
        if (!configuredApiKey.isBlank()) {
            return configuredApiKey;
        }

        return AiCommitGenSecretStore.getEffectiveApiKey();
    }

    private String getSelectedModel() {
        Object selectedModel = modelComboBox.getEditor().getItem();
        return selectedModel == null ? "" : selectedModel.toString().trim();
    }

    private String getSelectedCommitLanguage() {
        Object selectedCommitLanguage = commitLanguageComboBox.getEditor().getItem();
        return selectedCommitLanguage == null ? "" : selectedCommitLanguage.toString().trim();
    }

    private void setSelectedCommitLanguage(String commitLanguage) {
        String normalizedCommitLanguage = normalizeCommitLanguage(commitLanguage);
        if (!containsCommitLanguage(normalizedCommitLanguage)) {
            commitLanguageComboBox.addItem(normalizedCommitLanguage);
        }

        commitLanguageComboBox.setSelectedItem(normalizedCommitLanguage);
    }

    private boolean containsCommitLanguage(String commitLanguage) {
        for (int i = 0; i < commitLanguageComboBox.getItemCount(); i++) {
            if (commitLanguage.equals(commitLanguageComboBox.getItemAt(i))) {
                return true;
            }
        }

        return false;
    }

    private void setSelectedModel(String model) {
        String normalizedModel = normalizeModel(model);
        if (!containsModel(normalizedModel)) {
            modelComboBox.addItem(normalizedModel);
        }

        modelComboBox.setSelectedItem(normalizedModel);
    }

    private boolean containsModel(String model) {
        for (int i = 0; i < modelComboBox.getItemCount(); i++) {
            if (model.equals(modelComboBox.getItemAt(i))) {
                return true;
            }
        }

        return false;
    }

    private String getSelectedProviderApiType() {
        Object selectedProvider = providerComboBox.getSelectedItem();
        if (PROVIDER_OPENAI_COMPATIBLE.equals(selectedProvider)) {
            return AiProviderClientFactory.OPENAI_COMPATIBLE_CHAT_COMPLETIONS;
        }

        return AiProviderClientFactory.OPENAI_RESPONSES;
    }

    private String getProviderFromApiType(String apiType) {
        if (AiProviderClientFactory.OPENAI_COMPATIBLE_CHAT_COMPLETIONS.equals(apiType)) {
            return PROVIDER_OPENAI_COMPATIBLE;
        }

        return PROVIDER_OPENAI_OFFICIAL;
    }

    private String normalizeModel(String model) {
        String normalizedModel = model == null ? "" : model.trim();
        return normalizedModel.isEmpty() ? "" : normalizedModel;
    }

    private String normalizeBaseUrl(String baseUrl) {
        String normalizedBaseUrl = baseUrl == null ? "" : baseUrl.trim();
        if (normalizedBaseUrl.isEmpty()) {
            return "https://api.openai.com/v1";
        }

        return normalizedBaseUrl.endsWith("/")
                ? normalizedBaseUrl.substring(0, normalizedBaseUrl.length() - 1)
                : normalizedBaseUrl;
    }

    private String normalizeCommitLanguage(String commitLanguage) {
        String normalizedCommitLanguage = commitLanguage == null ? "" : commitLanguage.trim();
        return normalizedCommitLanguage.isEmpty() ? "English" : normalizedCommitLanguage;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private char[] toChars(String value) {
        return nullToEmpty(value).toCharArray();
    }
}
