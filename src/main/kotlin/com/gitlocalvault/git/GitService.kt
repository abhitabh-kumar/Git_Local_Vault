package com.gitlocalvault.git

import com.intellij.diff.DiffContentFactory
import com.intellij.diff.DiffManager
import com.intellij.diff.requests.SimpleDiffRequest
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.concurrency.AppExecutorUtil
import com.gitlocalvault.model.LocalChangesSnapshot
import git4idea.config.GitExecutableManager
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

@Service(Service.Level.PROJECT)
class GitService(private val project: Project) {

  private val log = Logger.getInstance(GitService::class.java)
  private var cachedRepositoryRoot: String? = null
  private var cachedRepositoryRootBasePath: String? = null

  fun findRepositoryRoot(startPath: String? = project.basePath): String? {
    val basePath = startPath ?: return null
    if (cachedRepositoryRoot != null && cachedRepositoryRootBasePath == basePath) {
      return cachedRepositoryRoot
    }
    val result = runGit(basePath, listOf("rev-parse", "--show-toplevel"))
    if (!result.isSuccess) {
      cachedRepositoryRoot = null
      cachedRepositoryRootBasePath = basePath
      return null
    }
    val root = result.stdout.trim().replace('\\', '/')
    cachedRepositoryRoot = root
    cachedRepositoryRootBasePath = basePath
    return root
  }

  fun invalidateRepositoryCache() {
    cachedRepositoryRoot = null
    cachedRepositoryRootBasePath = null
  }

  fun loadSnapshotAsync(): CompletableFuture<LocalChangesSnapshot> =
    CompletableFuture.supplyAsync({ loadSnapshot() }, AppExecutorUtil.getAppExecutorService())

  fun loadSnapshot(): LocalChangesSnapshot {
    val basePath = project.basePath
    if (basePath == null) {
      return LocalChangesSnapshot(
        repositoryRoot = null,
        errorMessage = "No Git repository found.",
      )
    }

    val repositoryRoot = findRepositoryRoot(basePath)
    if (repositoryRoot == null) {
      return LocalChangesSnapshot(
        repositoryRoot = null,
        errorMessage = "No Git repository found.",
      )
    }

    return try {
      val skipWorktree = getSkipWorktreeFiles(repositoryRoot)
      val status = getStatus(repositoryRoot)
      val entries = GitStatusParser.parsePorcelainOutput(status.stdout)
      GitStatusParser.buildSnapshot(repositoryRoot, skipWorktree, entries)
    }
    catch (ex: GitExecutionException) {
      log.warn("Unable to read Git status", ex)
      LocalChangesSnapshot(
        repositoryRoot = repositoryRoot,
        errorMessage = buildSafeErrorMessage(ex),
      )
    }
    catch (ex: Exception) {
      log.warn("Unexpected error while reading Git status", ex)
      LocalChangesSnapshot(
        repositoryRoot = repositoryRoot,
        errorMessage = "Unable to read Git status.",
      )
    }
  }

  fun getSkipWorktreeFiles(repositoryRoot: String): Set<String> {
    val result = runGit(repositoryRoot, listOf("ls-files", "-v"))
    if (!result.isSuccess) {
      throw GitExecutionException("Git ls-files failed.", result)
    }
    return GitStatusParser.parseSkipWorktreeOutput(result.stdout)
  }

  fun getStatus(repositoryRoot: String): GitCommandResult {
    val result = runGit(repositoryRoot, listOf("status", "--porcelain=v1", "-uall"))
    if (!result.isSuccess) {
      throw GitExecutionException("Git status failed.", result)
    }
    return result
  }

  fun markSkipWorktree(relativePath: String): Boolean =
    updateSkipWorktree(relativePath, skip = true)

  fun removeSkipWorktree(relativePath: String): Boolean =
    updateSkipWorktree(relativePath, skip = false)

  private fun updateSkipWorktree(relativePath: String, skip: Boolean): Boolean {
    val repositoryRoot = findRepositoryRoot() ?: run {
      notify("No Git repository found.", NotificationType.ERROR)
      return false
    }
    val flag = if (skip) "--skip-worktree" else "--no-skip-worktree"
    val result = runGit(repositoryRoot, listOf("update-index", flag, "--", relativePath))
    if (result.isSuccess) {
      invalidateRepositoryCache()
      val message = if (skip) {
        "Marked as skip-worktree: $relativePath"
      }
      else {
        "Removed skip-worktree: $relativePath"
      }
      notify(message, NotificationType.INFORMATION)
      return true
    }
    notify(buildSafeErrorMessage(GitExecutionException("Git update-index failed.", result)), NotificationType.ERROR)
    return false
  }

  fun isSkipWorktree(relativePath: String): Boolean {
    val repositoryRoot = findRepositoryRoot() ?: return false
    val normalized = normalizePath(relativePath)
    return getSkipWorktreeFiles(repositoryRoot).any { normalizePath(it) == normalized }
  }

  private fun normalizePath(path: String): String =
    path.replace('\\', '/').trim('/')

  fun showDiff(relativePath: String) {
    val repositoryRoot = findRepositoryRoot() ?: run {
      notify("No Git repository found.", NotificationType.ERROR)
      return
    }
    val absolutePath = Path.of(repositoryRoot, relativePath).normalize().toString()
    val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByPath(absolutePath)
    if (virtualFile == null || !virtualFile.exists()) {
      notify("File not found: $relativePath", NotificationType.WARNING)
      return
    }

    AppExecutorUtil.getAppExecutorService().execute {
      try {
        val headResult = runGit(repositoryRoot, listOf("show", "HEAD:$relativePath"))
        ApplicationManager.getApplication().invokeLater {
          if (!headResult.isSuccess) {
            notify("Unable to show diff for $relativePath", NotificationType.WARNING)
            return@invokeLater
          }
          try {
            val factory = DiffContentFactory.getInstance()
            val left = factory.create(project, headResult.stdout, virtualFile.fileType)
            val right = factory.create(project, virtualFile)
            val request = SimpleDiffRequest(
              "Diff: $relativePath",
              left,
              right,
              "Repository",
              "Local",
            )
            DiffManager.getInstance().showDiff(project, request)
          }
          catch (ex: Exception) {
            log.warn("Failed to show diff for $relativePath", ex)
            notify("Unable to show diff for $relativePath", NotificationType.ERROR)
          }
        }
      }
      catch (ex: Exception) {
        log.warn("Failed to show diff for $relativePath", ex)
        ApplicationManager.getApplication().invokeLater {
          notify("Unable to show diff for $relativePath", NotificationType.ERROR)
        }
      }
    }
  }

  fun resolveVirtualFile(relativePath: String): VirtualFile? {
    val repositoryRoot = findRepositoryRoot() ?: return null
    val absolutePath = Path.of(repositoryRoot, relativePath).normalize().toString()
    return LocalFileSystem.getInstance().refreshAndFindFileByPath(absolutePath)
  }

  fun resolveAbsolutePath(relativePath: String): String? {
    val repositoryRoot = findRepositoryRoot() ?: return null
    return Path.of(repositoryRoot, relativePath).normalize().toString()
  }

  fun addToGitignore(relativePath: String): Boolean {
    val repositoryRoot = findRepositoryRoot() ?: run {
      notify("No Git repository found.", NotificationType.ERROR)
      return false
    }
    val gitignore = File(repositoryRoot, ".gitignore")
    val entry = if (relativePath.endsWith('/')) relativePath.dropLast(1) else relativePath
    val lines = if (gitignore.exists()) gitignore.readLines() else emptyList()
    if (lines.any { it.trim() == entry }) {
      notify("Already listed in .gitignore: $entry", NotificationType.INFORMATION)
      return true
    }
    gitignore.appendText(buildString {
      if (lines.isNotEmpty() && lines.last().isNotBlank()) appendLine()
      appendLine(entry)
    })
    notify("Added to .gitignore: $entry", NotificationType.INFORMATION)
    return true
  }

  fun findGitRepository(virtualFile: VirtualFile): GitRepository? =
    GitRepositoryManager.getInstance(project).getRepositoryForFileQuick(virtualFile)

  fun runGit(workingDirectory: String, args: List<String>): GitCommandResult {
    val command = mutableListOf<String>()
    command += resolveGitExecutable()
    command += args

    val processBuilder = ProcessBuilder(command)
      .directory(File(workingDirectory))
      .redirectErrorStream(false)

    val process = try {
      processBuilder.start()
    }
    catch (_: Exception) {
      throw GitExecutionException("Git is not installed or not available on PATH.", null)
    }

    val stdoutFuture = CompletableFuture.supplyAsync {
      process.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
    }
    val stderrFuture = CompletableFuture.supplyAsync {
      process.errorStream.bufferedReader(StandardCharsets.UTF_8).readText()
    }

    val finished = process.waitFor(2, TimeUnit.MINUTES)
    if (!finished) {
      process.destroyForcibly()
      throw GitExecutionException("Git command timed out.", null)
    }

    return GitCommandResult(
      exitCode = process.exitValue(),
      stdout = stdoutFuture.get(5, TimeUnit.SECONDS),
      stderr = stderrFuture.get(5, TimeUnit.SECONDS),
    )
  }

  private fun resolveGitExecutable(): String {
    return try {
      GitExecutableManager.getInstance().getExecutable(project).toString()
    }
    catch (_: Exception) {
      "git"
    }
  }

  fun notify(message: String, type: NotificationType) {
    NotificationGroupManager.getInstance()
      .getNotificationGroup("Git Local Vault")
      .createNotification(message, type)
      .notify(project)
  }

  private fun buildSafeErrorMessage(ex: GitExecutionException): String {
    val gitMessage = ex.result?.combinedError?.lineSequence()
      ?.filter { line -> !containsSensitiveToken(line) }
      ?.take(5)
      ?.joinToString("\n")
      ?.trim()
      .orEmpty()

    return buildString {
      append("Unable to read Git status.")
      if (gitMessage.isNotEmpty()) {
        append("\n\nGit returned:\n")
        append(gitMessage)
      }
    }
  }

  private fun containsSensitiveToken(line: String): Boolean {
    val lower = line.lowercase()
    return SENSITIVE_TOKENS.any { lower.contains(it) }
  }

  companion object {
    private val SENSITIVE_TOKENS = listOf(
      "password",
      "secret",
      "token",
      "apikey",
      "clientsecret",
      "authorization",
    )

    fun getInstance(project: Project): GitService = project.getService(GitService::class.java)
  }
}
