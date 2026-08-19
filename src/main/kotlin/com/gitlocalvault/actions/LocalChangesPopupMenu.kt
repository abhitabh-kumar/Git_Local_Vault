package com.gitlocalvault.actions

import com.intellij.icons.AllIcons
import com.intellij.ide.actions.RevealFileAction
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.gitlocalvault.LocalChangesTree
import com.gitlocalvault.git.GitService
import com.gitlocalvault.model.ChangeCategory
import com.gitlocalvault.model.LocalChange
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.io.File
import javax.swing.JMenuItem
import javax.swing.JPopupMenu

object LocalChangesPopupMenu {

  fun createMouseListener(
    project: Project,
    tree: LocalChangesTree,
    selectedChangeProvider: () -> LocalChange?,
    refresh: () -> Unit,
  ): MouseAdapter = object : MouseAdapter() {
    override fun mousePressed(e: MouseEvent) = maybeShowPopup(e)
    override fun mouseReleased(e: MouseEvent) = maybeShowPopup(e)

    private fun maybeShowPopup(e: MouseEvent) {
      if (!e.isPopupTrigger) return
      val path = tree.getPathForLocation(e.x, e.y) ?: return
      tree.selectionPath = path
      val change = selectedChangeProvider()
      createPopup(project, change, refresh).show(e.component, e.x, e.y)
    }
  }

  private fun createPopup(project: Project, change: LocalChange?, refresh: () -> Unit): JPopupMenu {
    val popup = JPopupMenu()
    val gitService = GitService.getInstance(project)

    popup.add(item("Open File", AllIcons.FileTypes.Any_type) {
      change?.relativePath?.let { gitService.resolveVirtualFile(it) }?.let { file ->
        ApplicationManager.getApplication().invokeLater {
          FileEditorManager.getInstance(project).openFile(file, true)
        }
      }
    })

    if (change != null) {
      popup.add(item("Show Diff", AllIcons.Actions.Diff) {
        gitService.showDiff(change.relativePath)
      })
    }

    popup.add(item("Copy Path", AllIcons.Actions.Copy) {
      change?.relativePath?.let { copyToClipboard(it) }
    })

    popup.add(item("Reveal in Finder", AllIcons.Actions.MenuOpen) {
      change?.relativePath?.let { path ->
        gitService.resolveAbsolutePath(path)?.let { absolute ->
          val file = File(absolute)
          RevealFileAction.openDirectory(file.parentFile ?: file)
        }
      }
    })

    if (change != null) {
      popup.addSeparator()
      when (change.category) {
        ChangeCategory.SKIP_WORKTREE -> {
          popup.add(item("Remove Skip Worktree", AllIcons.Actions.Rollback) {
            if (gitService.removeSkipWorktree(change.relativePath)) refresh()
          })
        }
        ChangeCategory.UNTRACKED -> {
          popup.add(item("Add to .gitignore", AllIcons.General.Add) {
            val confirmed = Messages.showYesNoDialog(
              project,
              "Add \"${change.relativePath}\" to .gitignore?",
              "Add to .gitignore",
              Messages.getQuestionIcon(),
            )
            if (confirmed == Messages.YES && gitService.addToGitignore(change.relativePath)) {
              refresh()
            }
          })
        }
        else -> {
          popup.add(item("Mark as Skip Worktree", AllIcons.Vcs.Branch) {
            if (gitService.markSkipWorktree(change.relativePath)) refresh()
          })
        }
      }
    }

    return popup
  }

  private fun item(text: String, icon: javax.swing.Icon, action: () -> Unit): JMenuItem =
    JMenuItem(text, icon).apply {
      addActionListener { action() }
    }

  private fun copyToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
  }
}
