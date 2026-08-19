package com.gitlocalvault.git

import com.gitlocalvault.model.ChangeCategory
import com.gitlocalvault.model.LocalChange
import com.gitlocalvault.model.LocalChangesSnapshot

object GitStatusParser {

  data class ParsedStatusEntry(
    val relativePath: String,
    val category: ChangeCategory,
    val isDirectory: Boolean = false,
  )

  fun parsePorcelainLine(line: String): ParsedStatusEntry? {
    if (line.length < 4) return null
    val indexStatus = line[0]
    val workTreeStatus = line[1]
    if (indexStatus == '?' && workTreeStatus == '?') {
      val path = parsePath(line.substring(3))
      return ParsedStatusEntry(path, ChangeCategory.UNTRACKED, path.endsWith('/'))
    }

    val path = parsePath(extractPath(line))
    val category = categorize(indexStatus, workTreeStatus) ?: return null
    return ParsedStatusEntry(path, category)
  }

  fun parsePorcelainOutput(output: String): List<ParsedStatusEntry> =
    output.lineSequence()
      .map { it.trimEnd() }
      .filter { it.isNotEmpty() }
      .mapNotNull(::parsePorcelainLine)
      .toList()

  fun parseSkipWorktreeOutput(output: String): Set<String> =
    output.lineSequence()
      .map { it.trimEnd() }
      .filter { it.isNotEmpty() }
      .mapNotNull(::parseSkipWorktreeLine)
      .toSet()

  fun parseSkipWorktreeLine(line: String): String? {
    if (line.length < 3) return null
    val flag = line[0]
    if (flag != 'S') return null
    return line.substring(2).trim()
  }

  fun buildSnapshot(
    repositoryRoot: String?,
    skipWorktreePaths: Set<String>,
    statusEntries: List<ParsedStatusEntry>,
    errorMessage: String? = null,
  ): LocalChangesSnapshot {
    if (errorMessage != null) {
      return LocalChangesSnapshot(repositoryRoot = repositoryRoot, errorMessage = errorMessage)
    }
    if (repositoryRoot == null) {
      return LocalChangesSnapshot(repositoryRoot = null, errorMessage = "No Git repository found.")
    }

    val normalizedSkip = skipWorktreePaths.map { normalizePath(it) }.toSet()
    val changes = mutableListOf<LocalChange>()

    normalizedSkip.forEach { path ->
      changes += LocalChange(relativePath = path, category = ChangeCategory.SKIP_WORKTREE)
    }

    statusEntries.forEach { entry ->
      val path = normalizePath(entry.relativePath)
      if (path in normalizedSkip) return@forEach
      changes += LocalChange(
        relativePath = path,
        category = entry.category,
        isDirectory = entry.isDirectory,
      )
    }

    return LocalChangesSnapshot(repositoryRoot = repositoryRoot, changes = changes)
  }

  internal fun categorize(indexStatus: Char, workTreeStatus: Char): ChangeCategory? {
    if (indexStatus == '?' && workTreeStatus == '?') return ChangeCategory.UNTRACKED
    val staged = indexStatus != ' ' && indexStatus != '?'
    val modified = workTreeStatus == 'M' || workTreeStatus == 'T'
    return when {
      staged && modified -> ChangeCategory.STAGED_AND_MODIFIED
      staged -> ChangeCategory.STAGED
      modified || workTreeStatus == 'D' -> ChangeCategory.MODIFIED
      else -> null
    }
  }

  internal fun extractPath(line: String): String {
    val raw = line.substring(3)
    if (raw.contains(" -> ")) {
      return raw.substringAfter(" -> ")
    }
    return raw
  }

  internal fun parsePath(rawPath: String): String {
    val trimmed = rawPath.trim()
    if (trimmed.startsWith('"') && trimmed.endsWith('"')) {
      return unquote(trimmed)
    }
    return trimmed
  }

  internal fun unquote(value: String): String {
    val inner = value.substring(1, value.length - 1)
    return buildString(inner.length) {
      var i = 0
      while (i < inner.length) {
        val ch = inner[i]
        if (ch == '\\' && i + 1 < inner.length) {
          val next = inner[i + 1]
          when (next) {
            'n' -> append('\n')
            't' -> append('\t')
            'r' -> append('\r')
            '\\' -> append('\\')
            '"' -> append('"')
            else -> {
              append('\\')
              append(next)
            }
          }
          i += 2
        }
        else {
          append(ch)
          i++
        }
      }
    }
  }

  internal fun normalizePath(path: String): String =
    path.replace('\\', '/').trim('/')
}
