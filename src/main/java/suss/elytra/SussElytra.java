package suss.elytra;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

public class SussElytra implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(Paint::load);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof TitleScreen)) return;
            int x = width / 2 + 104, y = height / 4 + 48;
            Screens.getButtons(screen).add(ButtonWidget.builder(Text.empty(), b -> client.setScreen(new EditorScreen(screen)))
                    .dimensions(x, y, 20, 20).tooltip(Tooltip.of(Text.literal("Раскраска элитр"))).build());
            ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) ->
                    context.drawItem(new ItemStack(Items.ELYTRA), x + 2, y + 2));
        });
    }
}
