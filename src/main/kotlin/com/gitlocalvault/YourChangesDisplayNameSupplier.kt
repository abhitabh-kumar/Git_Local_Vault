package com.gitlocalvault

import com.intellij.openapi.util.NlsContexts
import java.util.function.Supplier

class YourChangesDisplayNameSupplier : Supplier<@NlsContexts.TabTitle String> {
  override fun get(): String = "Your Changes"
}
