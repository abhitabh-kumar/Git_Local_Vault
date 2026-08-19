package com.gitlocalvault

import com.gitlocalvault.model.ChangeCategory
import com.gitlocalvault.model.LocalChange
import javax.swing.Icon

sealed class LocalChangeTreeNode {
  abstract val icon: Icon?
  open val toolTip: String? = null

  data class CategoryNode(
    val category: ChangeCategory,
    val count: Int,
  ) : LocalChangeTreeNode() {
    val displayText: String = "${category.displayName} ($count)"
    override val icon: Icon? = LocalChangesIcons.forCategory(category)
    override val toolTip: String? = displayText
  }

  data class FileNode(
    val change: LocalChange,
  ) : LocalChangeTreeNode() {
    val fileName: String = change.relativePath.substringAfterLast('/')
    val parentPath: String = change.relativePath.substringBeforeLast('/', "")
    override val icon: Icon? = LocalChangesIcons.forFile(change)
    override val toolTip: String = change.relativePath
  }
}

fun LocalChange.fileName(): String = relativePath.substringAfterLast('/')

fun LocalChange.parentPath(): String = relativePath.substringBeforeLast('/', "")
