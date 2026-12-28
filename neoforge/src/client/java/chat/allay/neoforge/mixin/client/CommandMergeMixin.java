package chat.allay.neoforge.mixin.client;

import chat.allay.modcore.Elsewhere;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.neoforged.neoforge.client.ClientCommandHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The commands the server sent, before NeoForge merges the client's own into the same tree: so the mod knows whether
 * the server runs Allay itself. NeoForge asks the client for its commands right after, in the same call.
 */
@Mixin(value = ClientCommandHandler.class, remap = false)
abstract class CommandMergeMixin {
  // Since 26.4 the public overload builds the server's tree from the packet and hands it to this one.
  @Inject(method = "mergeServerCommands(Lcom/mojang/brigadier/CommandDispatcher;Lnet/minecraft/commands/CommandBuildContext;)Lnet/minecraft/commands/SuggestionBox;", at = @At("HEAD"))
  private static void allay$serverCommands(CommandDispatcher<SuggestionContext> server, CommandBuildContext context, CallbackInfoReturnable<SuggestionBox> callback) {
    Elsewhere.serverCommands(server.getRoot().getChildren().stream().map(node -> node.getName()).toList());
  }
}
