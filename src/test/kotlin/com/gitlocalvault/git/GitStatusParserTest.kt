package com.gitlocalvault.git

import com.gitlocalvault.model.ChangeCategory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GitStatusParserTest {

  @Test
  fun `parsePorcelainOutput maps standard statuses`() {
    val input = """
       M file.txt
      M  staged.txt
      MM both.txt
      ?? new.txt
    """.trimIndent()

    val entries = GitStatusParser.parsePorcelainOutput(input)
    assertEquals(
      listOf(
        ChangeCategory.MODIFIED,
        ChangeCategory.STAGED,
        ChangeCategory.STAGED_AND_MODIFIED,
        ChangeCategory.UNTRACKED,
      ),
      entries.map { it.category },
    )
    assertEquals(
      listOf("file.txt", "staged.txt", "both.txt", "new.txt"),
      entries.map { it.relativePath },
    )
  }

  @Test
  fun `parseSkipWorktreeOutput returns skip-worktree files only`() {
    val input = """
      H normal.txt
      S local.properties
      H another.txt
      S bootstrap.properties
    """.trimIndent()

    val result = GitStatusParser.parseSkipWorktreeOutput(input)
    assertEquals(setOf("local.properties", "bootstrap.properties"), result)
  }

  @Test
  fun `parsePorcelainOutput handles paths with spaces and unicode`() {
    val input = """
      ?? "file with spaces.properties"
      ?? folder/file.txt
      ?? 文件名.txt
    """.trimIndent()

    val entries = GitStatusParser.parsePorcelainOutput(input)
    assertEquals(3, entries.size)
    assertTrue(entries.any { it.relativePath == "file with spaces.properties" })
    assertTrue(entries.any { it.relativePath == "folder/file.txt" })
    assertTrue(entries.any { it.relativePath == "文件名.txt" })
  }

  @Test
  fun `buildSnapshot excludes skip-worktree files from other categories`() {
    val skip = setOf("config/local.properties")
    val entries = GitStatusParser.parsePorcelainOutput(" M config/local.properties\n M other.txt")
    val snapshot = GitStatusParser.buildSnapshot("/repo", skip, entries)

    assertEquals(2, snapshot.changes.size)
    assertEquals(
      ChangeCategory.SKIP_WORKTREE,
      snapshot.changes.first { it.relativePath == "config/local.properties" }.category,
    )
    assertEquals(
      ChangeCategory.MODIFIED,
      snapshot.changes.first { it.relativePath == "other.txt" }.category,
    )
  }

  @Test
  fun `buildSnapshot reports missing repository`() {
    val snapshot = GitStatusParser.buildSnapshot(null, emptySet(), emptyList())
    assertEquals("No Git repository found.", snapshot.errorMessage)
  }
}
