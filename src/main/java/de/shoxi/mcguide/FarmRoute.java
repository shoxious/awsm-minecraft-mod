package de.shoxi.mcguide;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;

/**
 * Rundgang: aufgezeichnete Punkte werden der Reihe nach immer wieder abgelaufen (letzter -> erster).
 * Steuert nur die Tasten vorwaerts/springen und die Blickrichtung, rein clientseitig.
 * Wartet, solange die Auto-Ernte gerade erntet oder nachpflanzt.
 */
final class FarmRoute {
	static final int MAX_POINTS = 16;
	private static final double REACHED = 0.6;
	private static final int STUCK_CHECK = 100;

	private static boolean running;
	private static int index;
	private static int stuckTicks;
	private static double stuckDist;

	static boolean running() {
		return running;
	}

	static void addPoint(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) return;
		List<int[]> route = GuideClient.settings.route;
		if (route.size() >= MAX_POINTS) {
			msg(player, "Rundgang: maximal " + MAX_POINTS + " Punkte", ChatFormatting.YELLOW);
			return;
		}
		BlockPos p = player.blockPosition();
		route.add(new int[] {p.getX(), p.getY(), p.getZ()});
		GuideClient.settings.save();
		msg(player, "Rundgang: Punkt " + route.size() + " gesetzt (" + p.getX() + " " + p.getY() + " " + p.getZ() + ")", ChatFormatting.GREEN);
	}

	static void clear(Minecraft mc) {
		stop(mc, null);
		GuideClient.settings.route.clear();
		GuideClient.settings.save();
		if (mc.player != null) msg(mc.player, "Rundgang: alle Punkte gelöscht", ChatFormatting.GRAY);
	}

	static void print(Minecraft mc) {
		if (mc.player == null) return;
		List<int[]> route = GuideClient.settings.route;
		if (route.isEmpty()) {
			mc.player.sendSystemMessage(Component.literal("Rundgang: noch keine Punkte. Hinstellen und /rundgang punkt (mind. 2)."));
			return;
		}
		StringBuilder sb = new StringBuilder("Rundgang (" + (running ? "läuft" : "aus") + "):");
		for (int i = 0; i < route.size(); i++) {
			int[] r = route.get(i);
			sb.append("\n ").append(i + 1).append(": ").append(r[0]).append(' ').append(r[1]).append(' ').append(r[2]);
		}
		mc.player.sendSystemMessage(Component.literal(sb.toString()));
	}

	static void toggle(Minecraft mc) {
		if (running) stop(mc, "Rundgang gestoppt");
		else start(mc);
	}

	static void start(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null) return;
		List<int[]> route = GuideClient.settings.route;
		if (route.size() < 2) {
			msg(player, "Rundgang: erst mindestens 2 Punkte setzen (/rundgang punkt)", ChatFormatting.YELLOW);
			return;
		}
		// beim naechstgelegenen Punkt einsteigen
		index = 0;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < route.size(); i++) {
			double d = horizontalDistSqr(player, route.get(i));
			if (d < best) {
				best = d;
				index = i;
			}
		}
		running = true;
		resetStuck(player);
		msg(player, "Rundgang läuft (" + route.size() + " Punkte)" + (GuideClient.settings.autoCrops ? "" : " – Auto-Ernte ist aus (F7)"),
			ChatFormatting.GREEN);
	}

	static void stop(Minecraft mc, String reason) {
		if (!running) return;
		running = false;
		mc.options.keyUp.setDown(false);
		mc.options.keyJump.setDown(false);
		if (reason != null && mc.player != null) msg(mc.player, reason, ChatFormatting.GRAY);
	}

	static void tick(Minecraft mc) {
		if (!running) return;
		LocalPlayer player = mc.player;
		List<int[]> route = GuideClient.settings.route;
		if (player == null || mc.level == null || route.size() < 2) {
			stop(mc, null);
			return;
		}
		if (!player.isAlive()) {
			stop(mc, "Rundgang gestoppt (gestorben)");
			return;
		}
		// selbst lenken (S/A/D) bricht ab
		if (mc.options.keyDown.isDown() || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown()) {
			stop(mc, "Rundgang gestoppt (von Hand gesteuert)");
			return;
		}
		if (mc.gui.screen() != null || AutoCrops.busy()) {
			// Menue offen oder Auto-Ernte arbeitet: stehen bleiben
			mc.options.keyUp.setDown(false);
			mc.options.keyJump.setDown(false);
			resetStuck(player);
			return;
		}
		if (index >= route.size()) index = 0;
		int[] t = route.get(index);
		double dx = t[0] + 0.5 - player.getX();
		double dz = t[2] + 0.5 - player.getZ();
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist < REACHED) {
			index = (index + 1) % route.size();
			resetStuck(player);
			return;
		}
		float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float diff = Mth.wrapDegrees(want - player.getYRot());
		player.setYRot(player.getYRot() + Mth.clamp(diff, -25f, 25f));
		player.setSprinting(false);
		mc.options.keyUp.setDown(Math.abs(diff) < 60f);
		// Stufe vor einem: springen, aber nie auf/von Ackerboden (zertrampelt ihn)
		mc.options.keyJump.setDown(player.horizontalCollision && player.onGround() && !nearFarmland(mc, player));

		if (++stuckTicks >= STUCK_CHECK) {
			if (stuckDist - dist < 0.5) {
				stop(mc, "Rundgang gestoppt: hängt fest auf dem Weg zu Punkt " + (index + 1));
				return;
			}
			stuckTicks = 0;
			stuckDist = dist;
		}
	}

	private static boolean nearFarmland(Minecraft mc, LocalPlayer player) {
		BlockPos feet = player.blockPosition();
		BlockPos ahead = feet.relative(player.getDirection());
		return mc.level.getBlockState(feet).is(Blocks.FARMLAND) || mc.level.getBlockState(feet.below()).is(Blocks.FARMLAND)
			|| mc.level.getBlockState(ahead).is(Blocks.FARMLAND) || mc.level.getBlockState(ahead.above()).is(Blocks.FARMLAND);
	}

	private static void resetStuck(LocalPlayer player) {
		stuckTicks = 0;
		int[] t = GuideClient.settings.route.isEmpty() ? null : GuideClient.settings.route.get(Math.min(index, GuideClient.settings.route.size() - 1));
		stuckDist = t == null ? 0 : Math.sqrt(horizontalDistSqr(player, t));
	}

	private static double horizontalDistSqr(LocalPlayer player, int[] t) {
		double dx = t[0] + 0.5 - player.getX();
		double dz = t[2] + 0.5 - player.getZ();
		return dx * dx + dz * dz;
	}

	private static void msg(LocalPlayer player, String text, ChatFormatting color) {
		player.sendOverlayMessage(Component.literal(text).withStyle(color));
	}

	private FarmRoute() {}
}
