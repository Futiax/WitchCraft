package com.diorama.api;

public record DioramaCameraDefaults(float yaw, float pitch, float zoom) {
    public static final DioramaCameraDefaults DEFAULT = new DioramaCameraDefaults(-38.0F, 28.0F, 1.0F);
}
