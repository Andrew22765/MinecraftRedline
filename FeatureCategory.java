package com.redline.visuals;

public enum FeatureCategory {
    VISUALS("Visuals"), HUD("HUD"), COSMETICS("Cosmetics"), PERFORMANCE("Performance"), MUSIC("Music");

    private final String title;
    FeatureCategory(String title) { this.title = title; }
    public String title() { return title; }
}
