package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.gitlocalvault.LocalChangesPanel
import com.gitlocalvault.git.GitService
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

class CopyPathAction : AnAction("Copy Path", "Copy relative repository path", AllIcons.Actions.Copy) {
  override fun actionPerformed(e: AnActionEvent) {
    val panel = e.getData(LocalChangesPanel.DATA_KEY) ?: return
    val path = panel.getSelectedRelativePath() ?: return
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(path), null)
  }
}
