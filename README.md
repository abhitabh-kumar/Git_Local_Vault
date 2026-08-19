# Git Local Vault

IntelliJ IDEA plugin that adds a **Your Changes** tab in the Version Control / Commit area. It surfaces local working-tree files that may not appear in IntelliJ's normal Git Changes view, especially files marked with `git update-index --skip-worktree`, along with untracked, modified, staged, and staged+modified files.

## Target Environment

| Component | Version |
|-----------|---------|
| IntelliJ IDEA | 2026.1.3 |
| Platform build | 261 |
| Gradle | 9.3.0 |
| JDK | 21 |
| Kotlin | 2.3.0 |

## Build

```bash
./gradlew clean build
```

This compiles the plugin, runs unit tests, and packages the distribution ZIP under `build/distributions/`.

## Run (Development IDE)

```bash
./gradlew runIde
```

Launches a sandbox IntelliJ instance with the plugin installed. Open a Git project and go to **Commit → Your Changes**.

## Debug

1. Open this project in IntelliJ IDEA 2026.1+.
2. Ensure **Gradle JVM** is set to JDK 21.
3. Create a **Gradle** run configuration for `runIde`, or run it from the Gradle tool window.
4. Set breakpoints in Kotlin sources under `src/main/kotlin`.
5. Start **Debug** on the `runIde` task.

Remote debugging is not required for normal plugin development; the sandbox IDE loads your plugin from `build/`.

## Package

```bash
./gradlew buildPlugin
```

Output: `build/distributions/git-local-vault-1.0.0.zip`

Install manually via **Settings → Plugins → ⚙ → Install Plugin from Disk…**

## Publish to JetBrains Marketplace

1. Create a [JetBrains Marketplace](https://plugins.jetbrains.com) vendor account.
2. Generate a signing certificate (optional but recommended):
   ```bash
   ./gradlew signPlugin
   ```
3. Configure publishing in `gradle.properties` / `build.gradle.kts` (`intellijPlatform.publishing.token`).
4. Publish:
   ```bash
   ./gradlew publishPlugin
   ```
5. Complete listing metadata (description, screenshots, privacy policy) in the Marketplace portal.

## Architecture

```
src/main/kotlin/com/gitlocalvault/
├── LocalChangesContentProvider.kt   # Commit tab integration
├── LocalChangesPanel.kt             # Main panel + refresh orchestration
├── LocalChangesTree.kt              # Category/file tree UI
├── LocalChangesRefreshCoordinator.kt# Debounced auto-refresh
├── YourChangesDisplayNameSupplier.kt# Tab title "Your Changes"
├── git/
│   ├── GitService.kt                # Git command execution + diff
│   ├── GitStatusParser.kt           # Porcelain & skip-worktree parsing
│   └── GitCommandResult.kt          # Process result wrapper
├── model/
│   └── LocalChange.kt               # Domain models
└── actions/
    └── LocalChangesPopupMenu.kt     # Context menu actions
```

### Commit / Version Control Tab Integration

The plugin registers a `com.intellij.changesViewContent` extension in `plugin.xml`:

```xml
<changesViewContent
    tabName="your-changes"
    className="com.gitlocalvault.LocalChangesContentProvider"
    displayNameSupplierClassName="com.gitlocalvault.YourChangesDisplayNameSupplier"
    isInCommitToolWindow="true"/>
```

`LocalChangesContentProvider` implements `ChangesViewContentProvider`. When the **Your Changes** tab is first selected, IntelliJ calls `initContent()` which returns `LocalChangesPanel`. The tab appears alongside **Commit** and **Stash** in the Commit tool window.

### Skip-Worktree Detection

1. `GitService.findRepositoryRoot()` runs `git rev-parse --show-toplevel` from the project base path.
2. `GitService.getSkipWorktreeFiles()` runs `git ls-files -v`.
3. `GitStatusParser.parseSkipWorktreeOutput()` collects lines starting with `S` (skip-worktree flag).
4. `GitService.getStatus()` runs `git status --porcelain=v1 -uall`.
5. `GitStatusParser.buildSnapshot()` merges results: skip-worktree paths are shown under **Skip Worktree** and excluded from other categories.

Files are opened from the **local working tree** via `LocalFileSystem` — never from Git objects — so local configuration values remain intact.

### Important Classes

| Class | Role |
|-------|------|
| `LocalChangesContentProvider` | Extension point entry; creates/disposes the panel |
| `LocalChangesPanel` | Toolbar, tree, empty/error states, refresh lifecycle |
| `LocalChangesTree` | Hierarchical tree grouped by category |
| `GitService` | All Git process execution, diff, skip-worktree actions |
| `GitStatusParser` | Pure parsing logic (unit tested) |
| `LocalChangesRefreshCoordinator` | Listens to VCS/branch changes with 400ms debounce |
| `LocalChangesPopupMenu` | Open, diff, copy path, reveal, skip-worktree, gitignore |

## Context Menu Actions

- **Open File** — opens the local working-tree file
- **Show Diff** — repository (HEAD) vs local using IntelliJ diff APIs
- **Copy Path** — copies relative repository path
- **Reveal in Finder** — shows file in system file manager
- **Mark as Skip Worktree** / **Remove Skip Worktree**
- **Add to .gitignore** — with confirmation dialog

## Security

Git commands use `ProcessBuilder` with argument lists (no shell). File contents and secrets are never logged.

## License

Apache 2.0
