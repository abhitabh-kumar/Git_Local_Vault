package com.gitlocalvault

import com.intellij.openapi.actionSystem.DataKey
import com.intellij.openapi.actionSystem.DataProvider
import com.intellij.openapi.actionSystem.PlatformDataKeys
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.CommonShortcuts
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.gitlocalvault.actions.LocalChangesPopupMenu
import com.gitlocalvault.git.GitService
import com.gitlocalvault.model.ChangeCategory
import com.gitlocalvault.model.LocalChange
import com.gitlocalvault.model.LocalChangesSnapshot
import java.awt.BorderLayout
import javax.swing.JPanel
import javax.swing.tree.DefaultMutableTreeNode

class LocalChangesPanel(private val project: Project) :
  SimpleToolWindowPanel(true, true),
  Disposable,
  DataProvider {

  private val gitService = GitService.getInstance(project)
  private val refreshCoordinator = LocalChangesRefreshCoordinator(project, this::scheduleRefresh)
  private val tree = LocalChangesTree(project)
  private val emptyLabel = JBLabel("", JBLabel.CENTER).apply {
    isVisible = false
  }
  private val errorLabel = JBLabel("", JBLabel.CENTER).apply {
    foreground = com.intellij.ui.JBColor.RED
    isVisible = false
  }
  private val centerPanel = JPanel(BorderLayout()).apply {
    add(JBScrollPane(tree), BorderLayout.CENTER)
    add(emptyLabel, BorderLayout.SOUTH)
    add(errorLabel, BorderLayout.NORTH)
  }

  private var currentSnapshot: LocalChangesSnapshot? = null
  private var isRefreshing = false

  init {
    setContent(centerPanel)
    toolbar = LocalChangesToolbar.create(project, this::refresh)
    tree.addMouseListener(
      LocalChangesPopupMenu.createMouseListener(project, tree, this::getSelectedChange, this::refresh),
    )
    registerShortcuts()
    refreshCoordinator.start(this)
    refresh()
  }

  private fun registerShortcuts() {
    object : AnAction() {
      override fun actionPerformed(e: com.intellij.openapi.actionSystem.AnActionEvent) {
        showDiffForSelected()
      }
    }.registerCustomShortcutSet(CommonShortcuts.getDiff(), tree, this)
  }

  override fun getData(dataId: String): Any? {
    if (DATA_KEY.`is`(dataId)) return this
    if (PlatformDataKeys.CONTEXT_COMPONENT.`is`(dataId)) return tree
    return null
  }

  fun refresh() {
    if (isRefreshing) return
    isRefreshing = true
    tree.isEnabled = false

    gitService.loadSnapshotAsync().whenComplete { snapshot, error ->
      ApplicationManager.getApplication().invokeLater {
        isRefreshing = false
        tree.isEnabled = true
        if (error != null) {
          showError("Unable to read Git status.")
        }
        else {
          applySnapshot(snapshot)
        }
      }
    }
  }

  private fun scheduleRefresh() {
    ApplicationManager.getApplication().invokeLater {
      if (!isRefreshing) refresh()
    }
  }

  private fun applySnapshot(snapshot: LocalChangesSnapshot) {
    currentSnapshot = snapshot
    val expandedPaths = tree.captureExpandedCategoryPaths()
    val selectedPath = tree.getSelectedFileNode()?.change?.relativePath

    when {
      snapshot.hasError -> showError(snapshot.errorMessage.orEmpty())
      snapshot.isEmpty -> showEmptyState()
      else -> showChanges(snapshot, expandedPaths, selectedPath)
    }
  }

  private fun showError(message: String) {
    errorLabel.text = message
    errorLabel.isVisible = true
    emptyLabel.isVisible = false
    tree.clearTree()
  }

  private fun showEmptyState() {
    errorLabel.isVisible = false
    emptyLabel.text = "<html><center>No local changes found.<br/>Your working tree is clean.</center></html>"
    emptyLabel.isVisible = true
    tree.clearTree()
  }

  private fun showChanges(
    snapshot: LocalChangesSnapshot,
    expandedPaths: Set<String>,
    selectedPath: String?,
  ) {
    errorLabel.isVisible = false
    emptyLabel.isVisible = false
    tree.setSnapshot(snapshot, expandedPaths, selectedPath)
  }

  fun getSelectedChange(): LocalChange? = tree.getSelectedFileNode()?.change

  fun getSelectedRelativePath(): String? = getSelectedChange()?.relativePath

  fun showDiffForSelected() {
    val path = getSelectedRelativePath() ?: return
    gitService.showDiff(path)
  }

  fun openSelectedFile() {
    val path = getSelectedRelativePath() ?: return
    openRelativePath(path)
  }

  fun openRelativePath(relativePath: String) {
    val file = gitService.resolveVirtualFile(relativePath) ?: return
    openVirtualFile(file)
  }

  fun openVirtualFile(file: VirtualFile) {
    ApplicationManager.getApplication().invokeLater {
      FileEditorManager.getInstance(project).openFile(file, true)
    }
  }

  fun hasSkipWorktreeFiles(): Boolean =
    currentSnapshot?.changesByCategory(ChangeCategory.SKIP_WORKTREE)?.isNotEmpty() == true

  override fun dispose() {
    refreshCoordinator.dispose()
  }

  companion object {
    @JvmField
    val DATA_KEY: DataKey<LocalChangesPanel> = DataKey.create("LocalChangesPanel")
  }
}
