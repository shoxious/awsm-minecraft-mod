package de.shoxi.mcguide.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;

/** startDestroyBlock meldet den gewaehlten Slot nicht selbst an den Server; das holen wir hiermit nach. */
@Mixin(MultiPlayerGameMode.class)
public interface GameModeInvoker {
	@Invoker("ensureHasSentCarriedItem")
	void mcguide$syncSelectedSlot();
}
