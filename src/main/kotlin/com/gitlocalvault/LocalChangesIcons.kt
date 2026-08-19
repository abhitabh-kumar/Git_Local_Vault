package com.gitlocalvault

import com.intellij.icons.AllIcons
import com.gitlocalvault.model.ChangeCategory
import com.gitlocalvault.model.LocalChange
import javax.swing.Icon

object LocalChangesIcons {
  fun forCategory(category: ChangeCategory): Icon = when (category) {
    ChangeCategory.SKIP_WORKTREE -> AllIcons.Vcs.Branch
    ChangeCategory.MODIFIED -> AllIcons.Actions.Edit
    ChangeCategory.STAGED -> AllIcons.RunConfigurations.TestState.Run
    ChangeCategory.STAGED_AND_MODIFIED -> AllIcons.Actions.Diff
    ChangeCategory.UNTRACKED -> AllIcons.General.Add
  }

  fun forFile(change: LocalChange): Icon = when {
    change.isDirectory -> AllIcons.Nodes.Folder
    else -> AllIcons.FileTypes.Any_type
  }
}
