package com.diorama.api;

import net.minecraft.network.chat.Component;

public record DioramaStep(int startTick, Component label) {
}
