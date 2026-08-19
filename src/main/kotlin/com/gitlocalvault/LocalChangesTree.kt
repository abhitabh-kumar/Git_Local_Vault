package com.gitlocalvault

import com.intellij.openapi.project.Project
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil
import com.gitlocalvault.git.GitService
import com.gitlocalvault.model.ChangeCategory
import com.gitlocalvault.model.LocalChangesSnapshot
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath

class LocalChangesTree(private val project: Project) : Tree() {

  private val gitService = GitService.getInstance(project)

  init {
    isRootVisible = false
    showsRootHandles = true
    cellRenderer = Renderer()
    addMouseListener(DoubleClickHandler())
  }

  fun clearTree() {
    model = DefaultTreeModel(DefaultMutableTreeNode("root"))
  }

  fun setSnapshot(
    snapshot: LocalChangesSnapshot,
    expandedCategoryPaths: Set<String>,
    selectedPath: String?,
  ) {
    val root = DefaultMutableTreeNode("root")
    ChangeCategory.visibleCategories().forEach { category ->
      val changes = snapshot.changesByCategory(category)
      if (changes.isEmpty()) return@forEach
      val categoryNode = DefaultMutableTreeNode(
        LocalChangeTreeNode.CategoryNode(category, changes.size),
      )
      changes.forEach { change ->
        categoryNode.add(DefaultMutableTreeNode(LocalChangeTreeNode.FileNode(change)))
      }
      root.add(categoryNode)
    }
    model = DefaultTreeModel(root)
    restoreExpansion(expandedCategoryPaths, root)
    restoreSelection(selectedPath)
  }

  fun captureExpandedCategoryPaths(): Set<String> {
    val result = mutableSetOf<String>()
    val root = model?.root as? DefaultMutableTreeNode ?: return emptySet()
    for (i in 0 until root.childCount) {
      val categoryNode = root.getChildAt(i) as DefaultMutableTreeNode
      val category = (categoryNode.userObject as? LocalChangeTreeNode.CategoryNode)?.category ?: continue
      if (isExpanded(TreePath(categoryNode.path))) {
        result += category.name
      }
    }
    return result
  }

  fun getSelectedFileNode(): LocalChangeTreeNode.FileNode? {
    val node = lastSelectedPathComponent as? DefaultMutableTreeNode ?: return null
    return node.userObject as? LocalChangeTreeNode.FileNode
  }

  private fun restoreExpansion(expandedCategoryPaths: Set<String>, root: DefaultMutableTreeNode) {
    for (i in 0 until root.childCount) {
      val categoryNode = root.getChildAt(i) as DefaultMutableTreeNode
      val category = (categoryNode.userObject as? LocalChangeTreeNode.CategoryNode)?.category ?: continue
      if (category.name in expandedCategoryPaths || expandedCategoryPaths.isEmpty()) {
        expandPath(TreePath(categoryNode.path))
      }
    }
    if (expandedCategoryPaths.isEmpty() && root.childCount > 0) {
      TreeUtil.expandAll(this)
    }
  }

  private fun restoreSelection(selectedPath: String?) {
    if (selectedPath == null) return
    TreeUtil.treeNodeTraverser(model?.root as? DefaultMutableTreeNode).forEach { node ->
      val path = (node as DefaultMutableTreeNode).userObject
        .let { it as? LocalChangeTreeNode.FileNode }
        ?.change
        ?.relativePath
      if (path == selectedPath) {
        selectionPath = TreePath(node.path)
        scrollPathToVisible(selectionPath)
      }
    }
  }

  private inner class DoubleClickHandler : MouseAdapter() {
    override fun mouseClicked(e: MouseEvent) {
      if (e.clickCount != 2) return
      val path = getPathForLocation(e.x, e.y) ?: return
      val node = path.lastPathComponent as? DefaultMutableTreeNode ?: return
      val fileNode = node.userObject as? LocalChangeTreeNode.FileNode ?: return
      val relativePath = fileNode.change.relativePath
      when (fileNode.change.category) {
        ChangeCategory.SKIP_WORKTREE,
        ChangeCategory.MODIFIED,
        ChangeCategory.STAGED,
        ChangeCategory.STAGED_AND_MODIFIED,
        -> gitService.showDiff(relativePath)
        ChangeCategory.UNTRACKED -> {
          gitService.resolveVirtualFile(relativePath)?.let { vf ->
            com.intellij.openapi.fileEditor.FileEditorManager.getInstance(project).openFile(vf, true)
          }
        }
      }
    }
  }

  private class Renderer : ColoredTreeCellRenderer() {
    override fun customizeCellRenderer(
      tree: javax.swing.JTree,
      value: Any?,
      selected: Boolean,
      expanded: Boolean,
      leaf: Boolean,
      row: Int,
      hasFocus: Boolean,
    ) {
      val node = value as? DefaultMutableTreeNode ?: return
      when (val userObject = node.userObject) {
        is LocalChangeTreeNode.CategoryNode -> {
          icon = userObject.icon
          append(userObject.displayText, SimpleTextAttributes.REGULAR_ATTRIBUTES)
          toolTipText = userObject.toolTip
        }
        is LocalChangeTreeNode.FileNode -> {
          icon = userObject.icon
          append(userObject.fileName, SimpleTextAttributes.REGULAR_ATTRIBUTES)
          if (userObject.parentPath.isNotEmpty()) {
            append("  ${userObject.parentPath}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
          }
          toolTipText = userObject.toolTip
        }
        else -> append(value.toString(), SimpleTextAttributes.REGULAR_ATTRIBUTES)
      }
    }
  }
}
