package chat.allay.fabric

import chat.allay.core.PlanExtension
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicBoolean

/** Plan, when it's there: Allay's block on players' pages and in “Plugins Overview” ([PlanExtension]). */
object Plan {
  val available: Boolean by lazy { FabricLoader.getInstance().isModLoaded("plan") }

  /** Registers the extension, again after `/plan reload`. Call only when [available]. Returns a handle that unregisters it. */
  fun register(sources: PlanExtension.Sources): AutoCloseable {
    val log = LoggerFactory.getLogger("Allay")
    val on = AtomicBoolean(true)
    // Plan's listeners stay until the game quits, while a singleplayer game may start another server.
    val extension = PlanExtension.register(sources, { log.warn(it) }) { on.get() }
    return AutoCloseable {
      on.set(false)
      extension.close()
    }
  }
}
