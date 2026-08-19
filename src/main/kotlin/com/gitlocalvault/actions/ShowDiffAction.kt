package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.gitlocalvault.LocalChangesPanel
import com.gitlocalvault.git.GitService

class ShowDiffAction : AnAction("Show Diff", "Compare repository and local versions", AllIcons.Actions.Diff) {
  override fun actionPerformed(e: AnActionEvent) {
    val project = e.project ?: return
    val panel = e.getData(LocalChangesPanel.DATA_KEY) ?: return
    panel.showDiffForSelected()
  }
}
