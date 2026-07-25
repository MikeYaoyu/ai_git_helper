# AI Git Helper

AI Git Helper is an IntelliJ Platform plugin that generates Git commit messages from the Commit tool window.

## Features

- Generate commit messages from selected Git changes.
- Optionally include unversioned files.
- Support OpenAI official Responses API.
- Support OpenAI-compatible Chat Completions endpoints.
- Fetch available models from the configured provider.
- Configure output language.
- Maintain multiple reusable prompt templates.
- Store API keys with IntelliJ PasswordSafe, or read `OPENAI_API_KEY` from the environment.

## Data and privacy

When generating a commit message, AI Git Helper sends the selected change summary and file content snippets to the configured AI provider.

The plugin does not bundle an API key. You must configure your own key in Settings, or provide `OPENAI_API_KEY` in the environment.

If `Include unversioned files` is enabled, unversioned file contents may also be included in the request. Disable that option if you do not want unversioned files sent.

## Configuration

Open `Settings | Tools | AI Git Helper`.

- `Provider`: choose OpenAI Official or OpenAI Compatible.
- `Base URL`: API base URL, for example `https://api.openai.com/v1`.
- `OpenAI API Key`: stored in IntelliJ PasswordSafe.
- `Model`: enter a model manually or fetch available models.
- `Commit language`: language used for generated commit messages.
- `Active prompt`: prompt template used for generation.
- `Max diff characters`: maximum number of diff/content characters sent to the provider.

## Build

```bash
./gradlew buildPlugin
```

On Windows:

```powershell
.\gradlew.bat buildPlugin
```

If `buildPlugin` fails because the sandbox plugin JAR is locked, close the running sandbox IDE and run the command again.

## Verification

```bash
./gradlew verifyPlugin
```

On Windows:

```powershell
.\gradlew.bat verifyPlugin
```
