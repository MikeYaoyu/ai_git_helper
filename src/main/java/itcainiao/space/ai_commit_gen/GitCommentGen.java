package itcainiao.space.ai_commit_gen;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.vcs.CommitMessageI;
import com.intellij.openapi.vcs.VcsDataKeys;
import com.intellij.openapi.vcs.changes.Change;
import com.intellij.openapi.vcs.changes.ContentRevision;
import com.intellij.vcs.commit.CommitWorkflowUi;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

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

        Change[] changes = getCommitChanges(event);

        commitMessage.setCommitMessage(generateCommitMessage(changes));
    }

    private Change[] getCommitChanges(@NotNull AnActionEvent event) {
        CommitWorkflowUi commitWorkflowUi = event.getData(VcsDataKeys.COMMIT_WORKFLOW_UI);
        if (commitWorkflowUi != null) {
            List<Change> includedChanges = commitWorkflowUi.getIncludedChanges();
            if (!includedChanges.isEmpty()) {
                return includedChanges.toArray(Change[]::new);
            }

            List<Change> displayedChanges = commitWorkflowUi.getDisplayedChanges();
            if (!displayedChanges.isEmpty()) {
                return displayedChanges.toArray(Change[]::new);
            }
        }
        return new Change[]{};

    }

    private String generateCommitMessage(Change[] changes) {
        if (changes == null || changes.length == 0) {
            return "chore: update project files";
        }

        String changedFiles = Arrays.stream(changes)
                .map(this::getChangedFileName)
                .filter(Objects::nonNull)
                .distinct()
                .limit(5)
                .collect(Collectors.joining(", "));

        if (changedFiles.isBlank()) {
            return "chore: update project files";
        }

        return "chore: update " + changedFiles;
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
}
