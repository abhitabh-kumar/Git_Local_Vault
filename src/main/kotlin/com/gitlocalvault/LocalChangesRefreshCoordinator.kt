package com.gitlocalvault

import com.intellij.openapi.Disposable
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ChangeListAdapter
import com.intellij.openapi.vcs.changes.ChangeListListener
import com.intellij.util.concurrency.AppExecutorUtil
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class LocalChangesRefreshCoordinator(
  private val project: Project,
  private val onRefreshRequested: () -> Unit,
) : Disposable {

  private val disposed = AtomicBoolean(false)
  private var debouncedFuture: ScheduledFuture<*>? = null

  fun start(parentDisposable: Disposable) {
    val connection = project.messageBus.connect(parentDisposable)
    connection.subscribe(ChangeListListener.TOPIC, object : ChangeListAdapter() {
      override fun changeListsChanged() {
        requestDebouncedRefresh()
      }

      override fun unchangedFileStatusChanged() {
        requestDebouncedRefresh()
      }
    })
    connection.subscribe(GitRepository.GIT_REPO_CHANGE, GitRepositoryChangeListener {
      requestDebouncedRefresh()
    })
    requestDebouncedRefresh()
  }

  fun requestDebouncedRefresh() {
    if (disposed.get()) return
    debouncedFuture?.cancel(false)
    debouncedFuture = AppExecutorUtil.getAppScheduledExecutorService().schedule({
      if (!disposed.get() && !project.isDisposed) {
        onRefreshRequested()
      }
    }, DEBOUNCE_MS, TimeUnit.MILLISECONDS)
  }

  override fun dispose() {
    disposed.set(true)
    debouncedFuture?.cancel(false)
  }

  companion object {
    private const val DEBOUNCE_MS = 400L
  }
}
