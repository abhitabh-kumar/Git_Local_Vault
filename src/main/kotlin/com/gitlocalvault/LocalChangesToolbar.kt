package com.gitlocalvault

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.project.Project
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.impl.ActionToolbarImpl
import com.intellij.util.ui.JBUI

object LocalChangesToolbar {

  fun create(project: Project, onRefresh: () -> Unit): ActionToolbarImpl {
    val group = DefaultActionGroup(
      RefreshAction(onRefresh),
    )
    val toolbar = ActionManager.getInstance()
      .createActionToolbar("GitLocalVaultToolbar", group, true) as ActionToolbarImpl
    toolbar.targetComponent = null
    toolbar.component.border = JBUI.Borders.emptyLeft(8)
    return toolbar
  }

  private class RefreshAction(private val onRefresh: () -> Unit) : AnAction(
    "Refresh",
    "Refresh local changes",
    AllIcons.Actions.Refresh,
  ) {
    override fun actionPerformed(e: AnActionEvent) {
      onRefresh()
    }
  }
}
