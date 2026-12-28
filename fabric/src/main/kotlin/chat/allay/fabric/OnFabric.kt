package chat.allay.fabric

import chat.allay.core.PlanExtension
import chat.allay.modcore.Loader
import chat.allay.modcore.Perms
import chat.allay.modcore.ModGame

import me.lucko.fabric.api.permissions.v0.Permissions
import net.fabricmc.fabric.api.recipe.v1.ingredient.FabricIngredient
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.fabric.api.permission.v1.PermissionContext
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.permissions.PermissionLevel
import java.util.function.Predicate
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.crafting.Ingredient
import java.nio.file.Files
import java.nio.file.Path

/** Fabric as the shared mod's loader: Fabric Loader's mod list, Fabric API's ingredients, and fabric-permissions-api. */
object OnFabric : Loader {
  override val id = "fabric"
  override val software = "Fabric"
  override val placeholderApi = "placeholder-api"
  override val version: String get() = FabricLoader.getInstance().getModContainer("allay").map { it.metadata.version.friendlyString }.orElse("dev")
  override val config: Path get() = FabricLoader.getInstance().configDir
  override fun loaded(mod: String) = FabricLoader.getInstance().isModLoaded(mod)

  /** What Fabric API's own modules and the loader's built-ins are called: the list shows mods a player installed. */
  private val BUILT_IN = setOf("minecraft", "java", "fabricloader", "mixinextras")

  override fun mods(): List<Loader.ModInfo> = FabricLoader.getInstance().allMods
    .filter { mod -> mod.metadata.type != "builtin" && mod.metadata.id !in BUILT_IN && mod.containingMod.isEmpty }
    .map { Loader.ModInfo(it.metadata.id, it.metadata.name, it.metadata.version.friendlyString, it.metadata.description) }

  override fun custom(ingredient: Ingredient) = (ingredient as FabricIngredient).customIngredient != null

  private val owners = HashMap<String, String?>()

  /** The mod whose root paths hold the class; a module of Fabric API counts as Fabric API, the mod that carries it. */
  override fun owner(type: Class<*>): String? {
    // A lambda's class is its host's with $$Lambda after it; the host is what a jar holds.
    val host = type.name.substringBefore("$$")
    if (host in owners) return owners[host]
    val path = host.replace('.', '/') + ".class"
    val mod = FabricLoader.getInstance().allMods.firstOrNull { mod -> mod.rootPaths.any { root -> runCatching { Files.exists(root.resolve(path)) }.getOrDefault(false) } }
    var top = mod
    while (top != null && top.containingMod.isPresent) top = top.containingMod.get()
    return top?.metadata?.id.also { owners[host] = it }
  }

  // fabric-permissions-api comes with LuckPerms; its classes are touched only when it's loaded.
  private val permissions by lazy { loaded("fabric-permissions-api-v0") }

  override fun permission(source: CommandSourceStack, permission: String, fallback: Boolean) =
    if (permissions) Permissions.check(source, permission, fallback) else fallback

  override fun permission(player: ServerPlayer, permission: String, fallback: Boolean) =
    if (permissions) Permissions.check(player, permission, fallback) else fallback

  // Fabric API hands a requirement the sender, or on a copy of the tree the player behind it and their level.
  @Suppress("UNCHECKED_CAST")
  override fun requirement(permission: String): Predicate<CommandSourceStack> = PermissionPredicates.custom<PermissionContextOwner>({ context ->
    val source = PermissionContext.COMMAND_SOURCE_STACK.takeIf { it in context.keys() }?.let(context::get)
    val player = PermissionContext.ENTITY.takeIf { it in context.keys() }?.let(context::get) as? ServerPlayer
    when {
      source != null -> Perms.check(source, permission)
      player != null -> Perms.check(player, permission)
      else -> chat.allay.core.Permissions.byDefault(permission, context.permissionLevel().isEqualOrHigherThan(PermissionLevel.GAMEMASTERS))
    }
  }, chat.allay.core.Permissions.byDefault(permission, false)) as Predicate<CommandSourceStack>

  override fun integrations(game: ModGame): List<AutoCloseable> {
    if (!Plan.available) return emptyList()
    var plan: AutoCloseable? = null
    val allay = game.allay
    // Plan starts with the server too; by the first tick it's on.
    val later = game.platform.scheduler.later(1) {
      plan = Plan.register(PlanExtension.Sources(allay.settings, game.goals.store::snapshot, allay.reminders, allay.locales, allay.license, { allay.config }, { allay.watch?.status }, allay.usage.book))
    }
    return listOf(AutoCloseable {
      later.close()
      plan?.close()
    })
  }
}
