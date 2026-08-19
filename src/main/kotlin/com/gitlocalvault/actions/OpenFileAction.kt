package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.gitlocalvault.LocalChangesPanel

class OpenFileAction : AnAction("Open File", "Open the local working-tree file", AllIcons.FileTypes.Any_type) {
  override fun actionPerformed(e: AnActionEvent) {
    val project = e.project ?: return
    val panel = e.getData(LocalChangesPanel.DATA_KEY) ?: return
    panel.openSelectedFile()
  }
}
