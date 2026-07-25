package itcainiao.space.ai_commit_gen.provider;

import java.io.IOException;
import java.util.List;

public interface AiProviderClient {

    String generateCommitMessage(GenerateCommitMessageRequest request) throws IOException, InterruptedException;

    List<String> listModels() throws IOException, InterruptedException;
}
