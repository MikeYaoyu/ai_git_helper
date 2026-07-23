package itcainiao.space.ai_commit_gen.settings;

import com.intellij.credentialStore.CredentialAttributes;
import com.intellij.credentialStore.Credentials;
import com.intellij.ide.passwordSafe.PasswordSafe;
import org.jetbrains.annotations.Nullable;

public final class AiCommitGenSecretStore {

    private static final String SERVICE_NAME = "AiCommitGen.OpenAI";
    private static final String USER_NAME = "openai-api-key";

    private AiCommitGenSecretStore() {
    }

    public static @Nullable String getApiKey() {
        Credentials credentials = PasswordSafe.getInstance().get(createCredentialAttributes());
        if (credentials == null) {
            return null;
        }

        return credentials.getPasswordAsString();
    }

    public static @Nullable String getEffectiveApiKey() {
        String configuredApiKey = getApiKey();
        if (configuredApiKey != null && !configuredApiKey.isBlank()) {
            return configuredApiKey;
        }

        String environmentApiKey = System.getenv("OPENAI_API_KEY");
        if (environmentApiKey != null && !environmentApiKey.isBlank()) {
            return environmentApiKey;
        }

        return null;
    }

    public static void setApiKey(@Nullable String apiKey) {
        String normalizedApiKey = apiKey == null ? "" : apiKey.trim();
        Credentials credentials = normalizedApiKey.isEmpty()
                ? null
                : new Credentials(USER_NAME, normalizedApiKey);

        PasswordSafe.getInstance().set(createCredentialAttributes(), credentials);
    }

    private static CredentialAttributes createCredentialAttributes() {
        return new CredentialAttributes(SERVICE_NAME, USER_NAME);
    }
}
