package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.gitlocalvault.git.GitService

class MarkSkipWorktreeFromVcsAction : AnAction(
  "Mark as Skip Worktree",
  "Run git update-index --skip-worktree on selected file(s)",
  AllIcons.Vcs.Branch,
) {
  override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

  override fun update(e: AnActionEvent) {
    val project = e.project
    if (project == null) {
      e.presentation.isEnabledAndVisible = false
      return
    }
    val gitService = GitService.getInstance(project)
    val applicable = VcsSkipWorktreeActionUtil.getSelectedFiles(e)
      .mapNotNull { VcsSkipWorktreeActionUtil.toRepositoryRelativePath(project, it) }
      .filter { path -> !gitService.isSkipWorktree(path) }
    e.presentation.isEnabledAndVisible = applicable.isNotEmpty()
  }

  override fun actionPerformed(e: AnActionEvent) {
    val project = e.project ?: return
    val gitService = GitService.getInstance(project)
    var changed = false
    VcsSkipWorktreeActionUtil.getSelectedFiles(e).forEach { file ->
      val relativePath = VcsSkipWorktreeActionUtil.toRepositoryRelativePath(project, file) ?: return@forEach
      if (gitService.markSkipWorktree(relativePath)) changed = true
    }
    if (changed) VcsSkipWorktreeActionUtil.refreshViews(project)
  }
}
