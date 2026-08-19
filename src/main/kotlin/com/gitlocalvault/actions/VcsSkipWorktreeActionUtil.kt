package com.gitlocalvault.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ChangeListManagerRefreshHelper
import com.intellij.openapi.vcs.VcsDataKeys
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.vfs.VirtualFile

internal object VcsSkipWorktreeActionUtil {

  fun getSelectedFiles(e: AnActionEvent): List<VirtualFile> {
    e.getData(VcsDataKeys.VIRTUAL_FILES)?.toList()?.let { if (it.isNotEmpty()) return it }
    e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY)?.toList()?.let { if (it.isNotEmpty()) return it }
    e.getData(CommonDataKeys.VIRTUAL_FILE)?.let { return listOf(it) }
    return emptyList()
  }

  fun toRepositoryRelativePath(project: Project, file: VirtualFile): String? {
    val repository = git4idea.repo.GitRepositoryManager.getInstance(project).getRepositoryForFileQuick(file)
      ?: return null
    val rootPath = repository.root.toNioPath()
    val filePath = file.toNioPath()
    if (!filePath.startsWith(rootPath)) return null
    return rootPath.relativize(filePath).toString().replace('\\', '/')
  }

  fun refreshViews(project: Project) {
    ChangeListManagerRefreshHelper.requestRefresh(project)
  }
}
