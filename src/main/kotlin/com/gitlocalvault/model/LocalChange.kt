package com.gitlocalvault.model

enum class ChangeCategory(val displayName: String, val order: Int) {
  SKIP_WORKTREE("Skip Worktree", 0),
  MODIFIED("Modified", 1),
  STAGED("Staged", 2),
  STAGED_AND_MODIFIED("Staged + Modified", 3),
  UNTRACKED("Untracked", 4);

  companion object {
    fun visibleCategories(): List<ChangeCategory> = entries.sortedBy { it.order }
  }
}

data class LocalChange(
  val relativePath: String,
  val category: ChangeCategory,
  val isDirectory: Boolean = false,
)

data class LocalChangesSnapshot(
  val repositoryRoot: String?,
  val changes: List<LocalChange> = emptyList(),
  val errorMessage: String? = null,
) {
  val hasRepository: Boolean get() = repositoryRoot != null
  val isEmpty: Boolean get() = changes.isEmpty() && errorMessage == null
  val hasError: Boolean get() = errorMessage != null

  fun changesByCategory(category: ChangeCategory): List<LocalChange> =
    changes.filter { it.category == category }.sortedBy { it.relativePath.lowercase() }
}
