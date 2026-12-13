package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.config.ConfigSetting;
import java.math.BigDecimal;

/** En el menu escribes segundos; el archivo conserva sus ticks originales. */
public final class ConfigNumberInput {
    private ConfigNumberInput() { }
    public static Object parse(ConfigSetting setting, String input) {
        if (!setting.path().endsWith("-ticks")) return setting.parse(input);
        if (input.length() > 4096) throw new IllegalArgumentException("input-long");
        try { return new BigDecimal(input.trim()).multiply(BigDecimal.valueOf(20)).longValueExact(); }
        catch (ArithmeticException | NumberFormatException error) { throw new IllegalArgumentException("format"); }
    }
}
