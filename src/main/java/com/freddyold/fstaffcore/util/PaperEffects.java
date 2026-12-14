package com.freddyold.fstaffcore.util;

import java.lang.reflect.Modifier;
import java.util.*;
import org.bukkit.Particle;
import org.bukkit.Sound;

/** Mantiene el YAML entre las versiones con Sound enum y las basadas en registros. */
public final class PaperEffects {
    private PaperEffects() {}
    private static final class Catalog {
        static final Map<String,Sound> SOUNDS = soundFields();
        static final List<String> NAMES = List.copyOf(SOUNDS.keySet());
    }

    private static Map<String,Sound> soundFields() {
        var values = new TreeMap<String,Sound>();
        for (var field : Sound.class.getFields()) {
            if (field.getType() != Sound.class || !Modifier.isStatic(field.getModifiers())) continue;
            try {
                var effect = (Sound) field.get(null);
                if (effect != null) values.put(field.getName(),effect);
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(field.getName(),ex);
            }
        }
        return Collections.unmodifiableMap(values);
    }

    public static List<String> sounds() { return Catalog.NAMES; }

    public static Sound sound(String name) {
        Sound value = Catalog.SOUNDS.get(name);
        if (value == null) throw new IllegalArgumentException("Sound: " + name);
        return value;
    }

    private static final Map<String,String> RENAMES = Map.ofEntries(
        Map.entry("SPELL_WITCH","WITCH"), Map.entry("TOTEM","TOTEM_OF_UNDYING"),
        Map.entry("REDSTONE","DUST"), Map.entry("SPELL","EFFECT"),
        Map.entry("SPELL_INSTANT","INSTANT_EFFECT"), Map.entry("VILLAGER_HAPPY","HAPPY_VILLAGER"),
        Map.entry("VILLAGER_ANGRY","ANGRY_VILLAGER"), Map.entry("SMOKE_NORMAL","SMOKE"),
        Map.entry("SMOKE_LARGE","LARGE_SMOKE"), Map.entry("CRIT_MAGIC","ENCHANTED_HIT"),
        Map.entry("ENCHANTMENT_TABLE","ENCHANT"), Map.entry("FIREWORKS_SPARK","FIREWORK"),
        Map.entry("EXPLOSION_NORMAL","POOF"), Map.entry("EXPLOSION_LARGE","EXPLOSION"),
        Map.entry("EXPLOSION_HUGE","EXPLOSION_EMITTER"), Map.entry("WATER_SPLASH","SPLASH")
    );
    private static final class Particles {
        static final Map<String,Particle> VALUES = aliases();
        static Map<String,Particle> aliases() {
            var values = new HashMap<String,Particle>();
            for (Particle p : Particle.values()) values.put(p.name(),p);
            RENAMES.forEach((oldName,newName) -> {
                if (values.containsKey(oldName)) values.putIfAbsent(newName,values.get(oldName));
                if (values.containsKey(newName)) values.putIfAbsent(oldName,values.get(newName));
            });
            return Map.copyOf(values);
        }
    }
    public static Particle particle(String name) {
        var value = Particles.VALUES.get(name);
        if (value == null) throw new IllegalArgumentException("Particle: " + name);
        return value;
    }
}
