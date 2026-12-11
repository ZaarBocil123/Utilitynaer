package com.crystalhub.event;

import net.minecraft.client.gui.DrawContext;

public record HudRenderEvent(DrawContext context, float tickDelta) {}
