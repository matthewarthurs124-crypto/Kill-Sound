package me.killsound;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class KillSound implements ClientModInitializer {
    private static final int TIMEOUT_TICKS = 100; // 5 seconds after your last hit
    private static final SoundEvent SOUND = SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("killsound", "kill"));
    // The mod is "off" while this file exists, so the setting survives restarts.
    private static final Path OFF_FLAG = FabricLoader.getInstance().getConfigDir().resolve("killsound.off");

    private final Map<LivingEntity, Integer> targets = new HashMap<>();
    private boolean enabled = !Files.exists(OFF_FLAG);

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("killsound", "main"));
        KeyMapping toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.killsound.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (enabled && level.isClientSide() && entity instanceof LivingEntity living && !living.isDeadOrDying()) {
                targets.put(living, TIMEOUT_TICKS);
            }
            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.consumeClick()) toggle(client);
            if (client.level == null) {
                targets.clear();
                return;
            }
            targets.entrySet().removeIf(entry -> {
                LivingEntity target = entry.getKey();
                if (target.isDeadOrDying()) {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(SOUND, 1.0f, 1.0f));
                    return true;
                }
                entry.setValue(entry.getValue() - 1);
                return target.isRemoved() || entry.getValue() <= 0;
            });
        });
    }

    private void toggle(Minecraft client) {
        enabled = !enabled;
        targets.clear();
        try {
            if (enabled) Files.deleteIfExists(OFF_FLAG);
            else Files.write(OFF_FLAG, new byte[0]);
        } catch (IOException e) {
            e.printStackTrace();
        }
        if (client.player != null) {
            client.player.displayClientMessage(Component.literal("Kill sound: " + (enabled ? "ON" : "OFF")), true);
        }
    }
}
