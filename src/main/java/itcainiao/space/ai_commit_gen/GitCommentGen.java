package itcainiao.space.ai_commit_gen;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.CommitMessageI;
import com.intellij.openapi.vcs.FilePath;
import com.intellij.openapi.vcs.VcsException;
import com.intellij.openapi.vcs.VcsDataKeys;
import com.intellij.openapi.vcs.changes.Change;
import com.intellij.openapi.vcs.changes.ChangeListManager;
import com.intellij.openapi.vcs.changes.ContentRevision;
import com.intellij.openapi.ui.Messages;
import itcainiao.space.ai_commit_gen.provider.AiProviderClient;
import itcainiao.space.ai_commit_gen.provider.AiProviderClientFactory;
import itcainiao.space.ai_commit_gen.provider.GenerateCommitMessageRequest;
import itcainiao.space.ai_commit_gen.settings.AiCommitGenSecretStore;
import itcainiao.space.ai_commit_gen.settings.AiCommitGenSettingsState;
import com.intellij.vcs.commit.CommitWorkflowUi;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

public class GitCommentGen extends AnAction {

    @Override
    public void update(@NotNull AnActionEvent event) {
        event.getPresentation().setEnabledAndVisible(
                event.getData(VcsDataKeys.COMMIT_MESSAGE_CONTROL) != null
        );
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent event) {
        CommitMessageI commitMessage = event.getData(VcsDataKeys.COMMIT_MESSAGE_CONTROL);
        if (commitMessage == null) {
            return;
        }

        CommitFiles commitFiles = getCommitFiles(event);
        Project project = event.getProject();
        AiCommitGenSettingsState.State state = AiCommitGenSettingsState.getInstance().getState();
        String apiKey = AiCommitGenSecretStore.getEffectiveApiKey();

        if (apiKey == null || apiKey.isBlank()) {
            Messages.showErrorDialog(project, "OpenAI API key is not configured.", "AI Git Helper");
            return;
        }

        commitMessage.setCommitMessage("Generating commit message...");

        ProgressManager.getInstance().run(new Task.Backgroundable(project, "Generating AI commit message", false) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                try {
                    indicator.setIndeterminate(true);

                    String diffSummary = createDiffSummary(commitFiles, state.maxDiffChars);
                    AiProviderClient client = AiProviderClientFactory.create(
                            state.apiType,
                            apiKey,
                            state.baseUrl
                    );
                    GenerateCommitMessageRequest request = new GenerateCommitMessageRequest(
                            state.model,
                            state.getActivePromptContent(),
                            state.commitLanguage,
                            diffSummary
                    );
                    String generatedCommitMessage = client.generateCommitMessage(request);

                    ApplicationManager.getApplication().invokeLater(() -> commitMessage.setCommitMessage(generatedCommitMessage));
                } catch (Exception exception) {
                    ApplicationManager.getApplication().invokeLater(() ->
                            Messages.showErrorDialog(project, exception.getMessage(), "AI Git Helper")
                    );
                }
            }
        });
    }

    private CommitFiles getCommitFiles(@NotNull AnActionEvent event) {
        CommitWorkflowUi commitWorkflowUi = event.getData(VcsDataKeys.COMMIT_WORKFLOW_UI);
        if (commitWorkflowUi != null) {
            List<Change> includedChanges = commitWorkflowUi.getIncludedChanges();
            List<Change> changes = includedChanges.isEmpty()
                    ? commitWorkflowUi.getDisplayedChanges()
                    : includedChanges;

            List<FilePath> unversionedFiles = getCommitUnversionedFiles(commitWorkflowUi);

            return new CommitFiles(
                    changes.toArray(Change[]::new),
                    unversionedFiles.toArray(FilePath[]::new)
            );
        }

        return new CommitFiles(new Change[]{}, getAllUnversionedFiles(event).toArray(FilePath[]::new));

    }

    private List<FilePath> getCommitUnversionedFiles(CommitWorkflowUi commitWorkflowUi) {
        if (!AiCommitGenSettingsState.getInstance().getState().includeUnversionedFiles) {
            return List.of();
        }

        List<FilePath> includedUnversionedFiles = commitWorkflowUi.getIncludedUnversionedFiles();
        if (!includedUnversionedFiles.isEmpty()) {
            return includedUnversionedFiles;
        }

        return commitWorkflowUi.getDisplayedUnversionedFiles();
    }

    private Collection<FilePath> getAllUnversionedFiles(@NotNull AnActionEvent event) {
        if (!AiCommitGenSettingsState.getInstance().getState().includeUnversionedFiles) {
            return List.of();
        }

        Project project = event.getProject();
        if (project == null) {
            return List.of();
        }

        return ChangeListManager.getInstance(project).getUnversionedFilesPaths();
    }

    private String createDiffSummary(CommitFiles commitFiles, int maxDiffChars) {
        if (commitFiles == null || (commitFiles.changes.length == 0 && commitFiles.unversionedFiles.length == 0)) {
            return "No file changes were detected.";
        }

        StringBuilder summary = new StringBuilder();
        Arrays.stream(commitFiles.changes).forEach(change -> appendChangeSummary(summary, change, maxDiffChars));
        Arrays.stream(commitFiles.unversionedFiles).forEach(filePath -> appendUnversionedFileSummary(summary, filePath, maxDiffChars));

        if (summary.length() > maxDiffChars) {
            return summary.substring(0, maxDiffChars) + "\n\n[Diff summary truncated]";
        }

        return summary.toString();
    }

    private void appendChangeSummary(StringBuilder summary, Change change, int maxDiffChars) {
        if (summary.length() >= maxDiffChars) {
            return;
        }

        summary.append("File: ").append(getChangedFileName(change)).append('\n');
        summary.append("Change type: ").append(change.getType()).append('\n');

        ContentRevision beforeRevision = change.getBeforeRevision();
        ContentRevision afterRevision = change.getAfterRevision();

        String beforeContent = getRevisionContent(beforeRevision);
        String afterContent = getRevisionContent(afterRevision);

        if (beforeContent != null && afterContent != null) {
            summary.append("Before:\n").append(truncate(beforeContent, remainingChars(summary, maxDiffChars))).append('\n');
            summary.append("After:\n").append(truncate(afterContent, remainingChars(summary, maxDiffChars))).append('\n');
        } else if (afterContent != null) {
            summary.append("Content:\n").append(truncate(afterContent, remainingChars(summary, maxDiffChars))).append('\n');
        } else if (beforeContent != null) {
            summary.append("Deleted content:\n").append(truncate(beforeContent, remainingChars(summary, maxDiffChars))).append('\n');
        }

        summary.append('\n');
    }

    private void appendUnversionedFileSummary(StringBuilder summary, FilePath filePath, int maxDiffChars) {
        if (summary.length() >= maxDiffChars) {
            return;
        }

        summary.append("File: ").append(filePath.getName()).append('\n');
        summary.append("Change type: UNVERSIONED\n");

        if (!filePath.isDirectory()) {
            String content = getFileContent(filePath);
            if (content != null) {
                summary.append("Content:\n").append(truncate(content, remainingChars(summary, maxDiffChars))).append('\n');
            }
        }

        summary.append('\n');
    }

    private String getRevisionContent(ContentRevision revision) {
        if (revision == null) {
            return null;
        }

        try {
            return revision.getContent();
        } catch (VcsException exception) {
            return null;
        }
    }

    private String getFileContent(FilePath filePath) {
        try {
            return Files.readString(filePath.getIOFile().toPath(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return null;
        }
    }

    private int remainingChars(StringBuilder summary, int maxDiffChars) {
        return Math.max(maxDiffChars - summary.length(), 0);
    }

    private String truncate(String content, int maxChars) {
        if (content == null || content.length() <= maxChars) {
            return content;
        }

        return content.substring(0, maxChars) + "\n[Content truncated]";
    }

    private String getChangedFileName(Change change) {
        ContentRevision afterRevision = change.getAfterRevision();
        if (afterRevision != null) {
            return afterRevision.getFile().getName();
        }

        ContentRevision beforeRevision = change.getBeforeRevision();
        if (beforeRevision != null) {
            return beforeRevision.getFile().getName();
        }

        return null;
    }

    private record CommitFiles(Change[] changes, FilePath[] unversionedFiles) {
    }
}
