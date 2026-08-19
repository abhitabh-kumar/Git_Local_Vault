package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.gitlocalvault.LocalChangesPanel
import com.gitlocalvault.git.GitService

class MarkSkipWorktreeAction : AnAction(
  "Mark as Skip Worktree",
  "Run git update-index --skip-worktree",
  AllIcons.Vcs.Branch,
) {
  override fun actionPerformed(e: AnActionEvent) {
    val project = e.project ?: return
    val panel = e.getData(LocalChangesPanel.DATA_KEY) ?: return
    val change = panel.getSelectedChange() ?: return
    if (GitService.getInstance(project).markSkipWorktree(change.relativePath)) {
      panel.refresh()
    }
  }
}
