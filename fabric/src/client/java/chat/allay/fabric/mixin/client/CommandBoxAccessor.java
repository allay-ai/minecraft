package chat.allay.fabric.mixin.client;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The tree inside a `CommandBox` (26.4), which the game keeps to itself. */
@Mixin(CommandBox.class)
public interface CommandBoxAccessor {
  @Accessor("dispatcher")
  CommandDispatcher<?> allay$dispatcher();
}
