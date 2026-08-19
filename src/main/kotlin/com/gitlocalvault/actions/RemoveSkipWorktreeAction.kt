package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.gitlocalvault.LocalChangesPanel
import com.gitlocalvault.git.GitService

class RemoveSkipWorktreeAction : AnAction(
  "Remove Skip Worktree",
  "Run git update-index --no-skip-worktree",
  AllIcons.Actions.Rollback,
) {
  override fun actionPerformed(e: AnActionEvent) {
    val project = e.project ?: return
    val panel = e.getData(LocalChangesPanel.DATA_KEY) ?: return
    val change = panel.getSelectedChange() ?: return
    if (GitService.getInstance(project).removeSkipWorktree(change.relativePath)) {
      panel.refresh()
    }
  }
}
