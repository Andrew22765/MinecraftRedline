package com.redline.visuals;

import com.redline.visuals.config.RedlineConfig;
import java.util.function.Function;

public record FeatureModule(String title, String description, FeatureCategory category,
                            Function<RedlineConfig.Data, Boolean> getter,
                            Toggle setter) {
    @FunctionalInterface
    public interface Toggle { void set(RedlineConfig.Data config, boolean enabled); }

    public boolean enabled() { return getter.apply(RedlineConfig.get()); }
    public void setEnabled(boolean enabled) {
        setter.set(RedlineConfig.get(), enabled);
        RedlineConfig.save();
    }
    public void toggle() { setEnabled(!enabled()); }
}
