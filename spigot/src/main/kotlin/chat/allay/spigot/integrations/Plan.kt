package chat.allay.spigot.integrations

import chat.allay.core.PlanExtension
import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin

/** Plan, when it's there: Allay's block on players' pages and in “Plugins Overview” ([PlanExtension]). */
object Plan {
  val available: Boolean get() = Bukkit.getPluginManager().isPluginEnabled("Plan")

  /** Registers the extension, again after `/plan reload` while Allay is on. Call only when [available]. Returns a handle that unregisters it. */
  fun register(plugin: JavaPlugin, sources: PlanExtension.Sources): AutoCloseable =
    PlanExtension.register(sources, plugin.logger::warning) { plugin.isEnabled }
}
