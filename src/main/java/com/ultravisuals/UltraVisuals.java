package com.ultravisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.item.BlockItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.world.entity.HumanoidArm;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

public final class UltraVisuals implements ClientModInitializer {
    public static final String ID = "ultravisuals";
    public static final Logger LOG = LoggerFactory.getLogger(ID);
    private final Set<Module> held = new HashSet<>();

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        KeyMapping menu = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.ultravisuals.menu", InputConstants.KEY_RSHIFT, category));

        KeyMapping freecam = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.ultravisuals.freecam", InputConstants.KEY_B, category));
        KeyMapping zoom = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.ultravisuals.zoom", InputConstants.KEY_Z, category));
        KeyMapping freelook = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.ultravisuals.freelook", InputConstants.KEY_V, category));
        // ".cfg save name" and the like are handled here and never reach the server.
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !Profiles.chat(message));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AutoTpa.message(message.getString());
            AutoJoiner.message(message.getString());
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            if (Modules.CROSSHAIR.enabled) Extras.crosshair(g);
            else original.extractRenderState(g, delta);
        });

        // Double click near a hand while the chat is open starts the hand editor.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof TitleScreen) {
                Screens.getWidgets(screen).add(Button.builder(Component.literal("UltraVisuals"),
                        button -> client.gui.setScreen(new MenuScreen(screen)))
                        .bounds(6, 6, 90, 20).build());
                return;
            }
            if (!(screen instanceof ChatScreen)) return;
            // Registered first, so grabbing a HUD element wins over the hand editor.
            ScreenMouseEvents.allowMouseClick(screen).register((current, event) ->
                    !HudEdit.click(event.x(), event.y(), event.button()));
            ScreenMouseEvents.allowMouseRelease(screen).register((current, event) -> {
                HudEdit.release();
                return true;
            });
            ScreenEvents.afterExtract(screen).register((current, g, mouseX, mouseY, delta) ->
                    HudEdit.frame(g, mouseX, mouseY, current.width, current.height));
            ScreenEvents.remove(screen).register(current -> HudEdit.release());
            long[] last = {0};
            ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> {
                boolean right = event.x() > current.width * 0.55;
                boolean left = event.x() < current.width * 0.45;
                if (event.button() != 0 || event.y() < current.height * 0.5
                        || event.y() > current.height - 20 || !(right || left)) return true;
                long now = System.currentTimeMillis();
                boolean twice = now - last[0] < 350;
                last[0] = now;
                if (!twice || client.player == null) return true;
                boolean mainIsRight = client.player.getMainArm() == HumanoidArm.RIGHT;
                client.gui.setScreen(new HandScreen(right == mainIsRight ? Modules.HAND_R : Modules.HAND_L));
                return false;
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new MenuScreen());
            }
            moduleKeys(client);
            AutoJoiner.tick(client);
            QuickCommands.tick(client);
            Freelook.tick(client, freelook.isDown() && !Freecam.active);
            boolean toggle = false;
            while (freecam.consumeClick()) toggle = !toggle;
            Freecam.tick(client, toggle);
            Effects.tick(client);
            Extras.tick(client);
            Combat.tick(client);
            Finder.tick(client);
            AutoCrit.tick(client);
            AimAssist.tick(client);
            TargetPearl.tick(client);
            AutoTotem.tick(client);
            TotemSkin.tick(client);
            Sparks.tick(client.level, client.isPaused());
            Weather.tick(client.level, client.player, client.isPaused());
            Perf.tick(client);
            NewHud.tick(client);
            NewFx.tick(client);
        });
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            Minecraft client = Minecraft.getInstance();
            Extras.zoom(client, zoom.isDown()); // every frame, for a smooth transition
            WorldVisuals.render(client);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "hud"), Hud::render);
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> NewFx.broke(level, pos, state));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && !player.isSpectator()
                    && player.getItemInHand(hand).getItem() instanceof BlockItem) {
                var clickedPos = hit.getBlockPos();
                var adjacentPos = clickedPos.relative(hit.getDirection());
                var targetPos = level.getBlockState(clickedPos).canBeReplaced() ? clickedPos : adjacentPos;
                var block = ((BlockItem) player.getItemInHand(hand).getItem()).getBlock();
                NewFx.expectPlacement((ClientLevel) level, targetPos, block.defaultBlockState());
            }
            return InteractionResult.PASS; // never changes the click itself
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && player == Minecraft.getInstance().player && !player.isSpectator()) {
                Effects.attack(Minecraft.getInstance(), entity);
                if (entity instanceof LivingEntity living) Combat.track(living);
            }
            return InteractionResult.PASS; // never changes the attack itself
        });
    }

    private void moduleKeys(Minecraft client) {
        for (Module m : Modules.ALL) {
            boolean down = m.key >= 0 && !Modules.locked(m) && client.gui.screen() == null
                    && InputConstants.isKeyDown(client.getWindow(), m.key);
            if (!down) {
                held.remove(m);
            } else if (held.add(m)) {
                Styles.toggle(m);
                Config.save();
            }
        }
    }
}
