package com.gitlocalvault.git

data class GitCommandResult(
  val exitCode: Int,
  val stdout: String,
  val stderr: String,
) {
  val isSuccess: Boolean get() = exitCode == 0
  val combinedError: String
    get() = listOf(stderr.trim(), stdout.trim())
      .filter { it.isNotEmpty() }
      .joinToString("\n")
}

class GitExecutionException(
  message: String,
  val result: GitCommandResult? = null,
) : Exception(message)
