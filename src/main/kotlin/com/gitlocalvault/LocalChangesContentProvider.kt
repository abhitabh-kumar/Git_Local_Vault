package com.gitlocalvault

import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ui.ChangesViewContentProvider
import com.intellij.openapi.vcs.changes.ui.ChangesViewContentManager
import com.intellij.ui.content.Content

class LocalChangesContentProvider(private val project: Project) : ChangesViewContentProvider {

  private var panel: LocalChangesPanel? = null

  override fun initTabContent(content: Content) {
    val created = LocalChangesPanel(project)
    panel = created
    content.setComponent(created)
    content.setDisposer {
      created.dispose()
      panel = null
    }
  }
}

class LocalChangesPreloader : ChangesViewContentProvider.Preloader {
  override fun preloadTabContent(content: Content) {
    content.putUserData(ChangesViewContentManager.ORDER_WEIGHT_KEY, 250)
  }
}
