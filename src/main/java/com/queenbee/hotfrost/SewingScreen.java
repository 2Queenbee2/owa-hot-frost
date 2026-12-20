package com.queenbee.hotfrost;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The Sewing Table screen: armor + material -> sewn armor, what's on it now, and an Unpick button. */
public class SewingScreen extends AbstractContainerScreen<SewingMenu> {
    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath(HotFrost.MODID, "textures/gui/sewing_table.png");
    private Button unpick;

    public SewingScreen(SewingMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176; imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        unpick = addRenderableWidget(Button.builder(Component.literal("Unpick"), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
        }).bounds(leftPos + 122, topPos + 58, 46, 16)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Take all the insulation off and get the materials back"))).build());
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight, 176, 166);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
        ItemStack armor = menu.armor();
        if (armor.isEmpty()) {
            g.drawString(font, "Put armor in the first slot", 8, 62, 0x707070, false);
            return;
        }
        List<String> sewn = Insulation.sewn(armor);
        int[] v = Insulation.of(armor);
        int max = Insulation.slots(armor);
        g.drawString(font, sewn.size() + "/" + max, 8, 62, sewn.size() >= max ? 0xA02020 : 0x404040, false);
        int x = 28;
        for (String id : sewn) {
            g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(id))), x, 58);
            x += 17;
        }
        g.drawString(font, Component.literal("🔥" + v[0] + " ❄" + v[1]).withStyle(ChatFormatting.DARK_RED), 82, 62, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (unpick != null) unpick.active = !Insulation.sewn(menu.armor()).isEmpty();
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
